package dev.sever.polarnight;
import java.net.*;
import java.util.*;
import java.io.IOException;
import java.security.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

// One local UDP hub on the phone that created the game. A snapshot can span many signed datagrams.
final class Peers implements Runnable {
    private static final int PORT=38614;
    private static final SecureRandom rng=new SecureRandom();
    private final String join, pin;
    private final boolean owner;
    private volatile boolean closed=false;
    private volatile DatagramSocket socket;
    volatile String status="Подключение…", local="", remote="";
    final long id;
    private static final long TTL=4700;
    private static final class Member {
        long seen,seq;
        String body;
        SocketAddress address;
    }
    private final Map<Long,Member> members=new LinkedHashMap<>();
    private void send(byte[] data,SocketAddress target)throws IOException{
        try{socket.send(new DatagramPacket(data,data.length,target));}
        catch(PortUnreachableException ignored){}
    }
    private void broadcast(Mac mac,StringBuilder batch)throws IOException{
        byte[] data=encode(mac,batch.toString());
        for(Member m:members.values())send(data,m.address);
    }
    private static long now(){return System.nanoTime()/1000000;}
    Peers(String join,String pin){
        this.owner=join.isEmpty();this.join=join;id=owner?1:2+(rng.nextLong()&0xffffffffffffL);
        this.pin=owner?Integer.toString(100000+rng.nextInt(900000)):pin;
    }
    void start(){new Thread(this,"Sever-Peer").start();}
    void close(){closed=true;DatagramSocket s=socket;if(s!=null)s.close();}
    String read(){return closed?"":remote;}
    static String addresses() throws Exception{
        List<String> all=new ArrayList<>();
        for(NetworkInterface dev:Collections.list(NetworkInterface.getNetworkInterfaces())){
            if(!dev.isUp()||dev.isLoopback())continue;
            for(InetAddress addr:Collections.list(dev.getInetAddresses()))
                if(addr instanceof Inet4Address&&addr.isSiteLocalAddress()){
                    String name=dev.getName();
                    if(name.startsWith("wlan")||name.startsWith("ap")||name.startsWith("swlan"))all.add(0,addr.getHostAddress());
                    else if(!name.startsWith("rmnet"))all.add(addr.getHostAddress());
                }
        }
        return String.join("  ",all);
    }
    private static byte[] encode(Mac mac,String text){
        byte[] body=text.getBytes(StandardCharsets.US_ASCII);
        byte[] bytes=Arrays.copyOf(body,body.length+32);
        System.arraycopy(mac.doFinal(body),0,bytes,body.length,32);return bytes;
    }
    public void run(){
        try{
            if(!pin.matches("[0-9]{6}")){status="Нужен шестизначный код";return;}
            InetAddress destination=null;
            if(!owner){
                if(!join.matches("([0-9]{1,3}\\.){3}[0-9]{1,3}")){status="Проверьте адрес IPv4";return;}
                destination=InetAddress.getByName(join);
                if(!destination.isSiteLocalAddress()||!(destination instanceof Inet4Address)){status="Нужен локальный IPv4";return;}
            }
            Mac mac=Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(("sever3-"+pin).getBytes(StandardCharsets.UTF_8),"HmacSHA256"));
            socket=new DatagramSocket(owner?PORT:0,InetAddress.getByName("0.0.0.0"));socket.setSoTimeout(18);socket.setReceiveBufferSize(262144);
            String label=owner?addresses():join;
            String waiting=owner?(label.isEmpty()?"Подключитесь к Wi-Fi или включите точку доступа":"Адрес  "+label+"   ·   код  "+pin):"Ищу игру по адресу "+join;
            status=waiting;
            InetSocketAddress hub=owner?null:new InetSocketAddress(destination,PORT);
            long next=0,started=now(),seq=0;
            byte[] buf=new byte[1280];
            while(!closed){
                long n=now();
                if(n>=next){
                    next=n+68;
                    for(Iterator<Member> it=members.values().iterator();it.hasNext();)
                        if(n-it.next().seen>=TTL)it.remove();
                    StringBuilder snapshot=new StringBuilder();
                    for(Map.Entry<Long,Member> pair:members.entrySet()){
                        if(snapshot.length()>0)snapshot.append(';');
                        snapshot.append(pair.getKey()).append(':').append(pair.getValue().body);
                    }
                    remote=snapshot.toString();
                    status=owner?waiting:members.containsKey(1L)?"В игре · "+join:
                        n-started>9000?"Нет ответа. Проверьте Wi-Fi, адрес и код":waiting;
                    String state=local;
                    if(!state.isEmpty()){
                        String own="SN3/"+id+"/"+(++seq)+"/"+state;
                        if(!owner)send(encode(mac,own),hub);
                        else if(!members.isEmpty()){
                            StringBuilder batch=new StringBuilder(own);
                            for(Map.Entry<Long,Member> pair:members.entrySet()){
                                Member m=pair.getValue();
                                String line=pair.getKey()+"/"+m.seq+"/"+m.body;
                                // MTU applies to one packet, never to the size of the party.
                                if(batch.length()+line.length()>1150){
                                    broadcast(mac,batch);batch=new StringBuilder("SN3/");
                                }else batch.append(';');
                                batch.append(line);
                            }
                            broadcast(mac,batch);
                        }
                    }
                }
                DatagramPacket p=new DatagramPacket(buf,buf.length);
                try{socket.receive(p);}catch(SocketTimeoutException e){continue;}
                SocketAddress from=p.getSocketAddress();
                if(!p.getAddress().isSiteLocalAddress()||(!owner&&!hub.equals(from)))continue;
                int len=p.getLength()-32;
                if(len<10||len>1160)continue;
                if(!MessageDigest.isEqual(mac.doFinal(Arrays.copyOf(buf,len)),Arrays.copyOfRange(buf,len,len+32)))continue;
                String msg=new String(buf,0,len,StandardCharsets.US_ASCII);
                if(!msg.startsWith("SN3/")||owner&&msg.indexOf(';')>=0)continue;
                for(String line:msg.substring(4).split(";")){
                    String[] f=line.split("/",3);
                    if(f.length!=3||!f[0].matches("[1-9][0-9]{0,14}")||
                        !f[1].matches("[0-9]{1,16}")||!f[2].matches("[-.,0-9]{8,300}"))continue;
                    long key=Long.parseLong(f[0]),counter=Long.parseLong(f[1]);
                    if(key==id)continue;
                    Member m=members.get(key);
                    if(m==null){m=new Member();m.address=from;members.put(key,m);}
                    // Relaying an old record must not extend its lifetime.
                    if(!from.equals(m.address)||counter<=m.seq)continue;
                    m.body=f[2];m.seq=counter;m.seen=now();
                }
            }
        }catch(Exception e){if(!closed)status="Не удалось открыть соединение. Проверьте локальную сеть";}
        finally{close();}
    }
}
