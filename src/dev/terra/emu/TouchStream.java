package dev.terra.emu;

import java.util.Arrays;

/** Converts Android pointer IDs to Linux type-B slots. Each QMP command ends in one SYN_REPORT. */
final class TouchStream {
    static final int LIMIT=5;
    private final int[] ids=new int[LIMIT],xs=new int[LIMIT],ys=new int[LIMIT];
    private int count;
    private final StringBuilder batch=new StringBuilder(1600);
    TouchStream(){Arrays.fill(ids,-1);}
    static int axis(float value,float min,float length){
        if(length<=1)return 0;
        return Math.max(0,Math.min(32767,Math.round((value-min)*32767f/(length-1))));
    }
    private int slot(int id){
        for(int i=0;i<LIMIT;i++)if(ids[i]==id)return i;
        return -1;
    }
    boolean position(int id,int x,int y){
        int i=slot(id);
        if(i<0||xs[i]==x&&ys[i]==y)return false;
        xs[i]=x;ys[i]=y;return true;
    }
    private void separator(){if(batch.length()>0)batch.append(',');}
    private void button(boolean pressed){
        separator();batch.append("{\"type\":\"btn\",\"data\":{\"button\":\"touch\",\"down\":").append(pressed).append("}}");
    }
    private void event(int i,String type,int track,char axis,int value){
        separator();batch.append("{\"type\":\"mtt\",\"data\":{\"type\":\"").append(type)
            .append("\",\"slot\":").append(i).append(",\"tracking-id\":").append(track)
            .append(",\"axis\":\"").append(axis).append("\",\"value\":").append(value).append("}}");
    }
    private String frame(int down,int up,boolean cancel){
        batch.setLength(0);
        if(count==0)return null;
        if(down>=0&&count==1)button(true);
        if(cancel||up>=0&&count==1)button(false);
        for(int i=0;i<LIMIT;i++){
            if(ids[i]<0)continue;
            if(cancel||i==up){
                event(i,cancel?"cancel":"end",-1,'x',0);
                ids[i]=-1;count--;continue;
            }
            event(i,i==down?"begin":"update",i,'x',0);
            event(i,"data",i,'x',xs[i]);event(i,"data",i,'y',ys[i]);
        }
        return "{\"execute\":\"input-send-event\",\"arguments\":{\"events\":["+batch+"]}}\n";
    }
    String down(int id,int x,int y){
        int i=slot(-1);
        if(id<0||i<0||slot(id)>=0)return null;
        ids[i]=id;count++;xs[i]=x;ys[i]=y;
        return frame(i,-1,false);
    }
    String move(){return frame(-1,-1,false);}
    String up(int id){int i=slot(id);return i<0?null:frame(-1,i,false);}
    String cancel(){return frame(-1,-1,true);}
}
