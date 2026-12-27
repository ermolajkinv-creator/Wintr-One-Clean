package dev.terra.emu;
import static dev.terra.emu.HarmonyTest.check;
public class TouchTest {
    public static void main(String[] args){
        check(GuestScreen.choose(360,820)==GuestScreen.COVER);
        check(GuestScreen.choose(774,845)==GuestScreen.INNER);
        check(GuestScreen.choose(1000,700)==GuestScreen.LANDSCAPE);
        check(GuestScreen.choose(360,640)==GuestScreen.PHONE);
        check(TouchStream.axis(42,43,800)==0&&TouchStream.axis(842,43,800)==32767);
        check(TouchStream.axis(62,12,101)==16384);
        TouchStream t=new TouchStream();
        check(t.move()==null);
        check(t.down(17,0,8).contains("\"down\":true"));
        check(t.down(17,9,10)==null);
        check(t.down(31,11,12).contains("\"slot\":1"));
        t.position(31,12345,23456);
        check(t.move().contains("23456"));
        check(t.up(17).contains("\"tracking-id\":-1"));
        check(!t.move().contains("\"slot\":0"));
        check(t.down(3,25,26).contains("\"slot\":0"));
        for(int i=4;i<7;i++)check(t.down(i,23456,11)!=null);
        check(t.down(9,203,205)==null);
        String up=t.cancel();
        check(up.contains("\"down\":false")&&up.split("\"cancel\"").length==6&&t.cancel()==null);
        if(args.length!=0){
            System.out.print(t.down(19,5000,7200));System.out.print(t.down(28,22000,17000));
            t.position(19,3000,6000);t.position(28,28000,22000);
            System.out.print(t.move());System.out.print(t.up(19));System.out.print(t.up(28));
        }else System.out.println("Touch IDs, slots, cancel, edges and Fold OK");
    }
}
