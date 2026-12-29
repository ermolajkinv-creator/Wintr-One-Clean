package dev.wintr.suite;

import java.util.Random;

public final class WaveQueueTest {
    private static int checked;
    private static void check(boolean ok) {
        if(!ok) throw new AssertionError("failed case "+(checked+1));
        checked++;
    }
    public static void main(String[] args) {
        WaveQueue q=new WaveQueue();
        Random random=new Random(13);
        check(q.tracks.size()==3);
        check(q.get("missing").id.equals("polar"));
        check(q.next("polar",-1,WaveQueue.ALL,false,random).id.equals("station"));
        check(q.next("station",1,WaveQueue.ALL,true,random).id.equals("polar"));
        check(q.next("rain",1,WaveQueue.ONE,true,random).id.equals("rain"));
        check(q.next("rain",1,WaveQueue.ONE,false,random).id.equals("station"));
        boolean distinct=true;
        for(int i=0;i<50;i++)distinct&=!q.next("station",1,WaveQueue.MIX,true,random).id.equals("station");
        check(distinct);
        check(!q.add("file:///private", "demo"));
        check(!q.add("https://example.test/test.mp3", "remote"));
        check(q.add("content://music/1","Ночь.MP3"));
        check(q.tracks.get(3).title.equals("Ночь"));
        check(!q.add("content://music/1","same"));
        check(q.add("content://music/2","\n  "));
        check(!q.tracks.get(4).title.isEmpty());
        check(q.next("station",1,0,false,random).imported());
        check(q.next("content://music/2",1,0,true,random).id.equals("polar"));
        for(int i=3;i<=WaveQueue.MAX;i++)q.add("content://music/"+i,"title");
        check(q.tracks.size()==3+WaveQueue.MAX);
        check(!q.add("content://music/full","overflow"));
        check(WaveQueue.clock(-1).equals("0:00"));
        check(WaveQueue.clock(3659999).equals("60:59"));
        System.out.println("PASS: "+checked+" queue checks");
    }
}
