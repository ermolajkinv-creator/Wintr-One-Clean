package dev.sever.polarnight;

public final class RoomSmoke {
    public static void main(String[] args) throws Exception {
        String invite = InternetRoom.invite();
        if (!InternetRoom.valid(invite)) throw new AssertionError("Bad code");
        InternetRoom a = new InternetRoom(invite,true), b = new InternetRoom(invite,false);
        InternetRoom c = new InternetRoom(InternetRoom.invite(),false);
        String host = "1.5,2.2,0.3,1,1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,20,0,12,0,0,0,0,911,3540,45001";
        String guest = "4.1,2.2,0.3,1,1,0,0,0,0,0,0,0,0,0,0,0,0,0,20,0,12,0,0,0,0,36,-1,45001";
        long t=System.currentTimeMillis();
        byte[] old=a.encode(guest,t),fresh=a.encode(host,t);
        b.receive(fresh,t);
        b.receive(old,t);
        long now=System.nanoTime()/1000000;
        if(!b.collect(now).equals("1:"+host))throw new AssertionError("Out of order packet");
        c.receive(fresh,t);
        if(!c.collect(now).isEmpty())throw new AssertionError("Unrelated room");
        byte[] next=a.encode(guest,t);
        next[next.length-1]^=1;b.receive(next,t);
        if(!b.collect(now).equals("1:"+host))throw new AssertionError("Unexpected update");
        if(!b.collect(now+5000).isEmpty())throw new AssertionError("Stale peer");
        System.out.println("PASS room isolation, ordering, integrity and timeout");
        if(args.length==0)return;
        // Only run against the test relay selected by the integration test harness.
        a.start();b.start();
        try{
            for(int i=0;i<100;i++){
                String one=a.exchange(host),two=b.exchange(guest);
                if(one.equals(b.id+":"+guest)&&two.equals("1:"+host)){
                    System.out.println("PASS both clients exchanged positions, outfits and dance over TLS");
                    return;
                }
                Thread.sleep(100);
            }
            throw new AssertionError(a.status()+" / "+b.status());
        }finally{a.close();b.close();}
    }
}
