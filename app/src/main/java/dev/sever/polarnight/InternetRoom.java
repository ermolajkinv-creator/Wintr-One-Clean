package dev.sever.polarnight;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import java.util.regex.Pattern;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.eclipse.paho.client.mqttv3.*;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;

/** Ephemeral QoS 0 snapshots. No names, addresses, invites or saves in MQTT payloads. */
final class InternetRoom implements Runnable {
    // Both endpoints use the same topic space. Some mobile networks filter raw MQTT.
    private static final String[] ENDPOINTS={"ssl://broker.emqx.io:8883","wss://broker.emqx.io:8084/mqtt"};
    private static final SecureRandom RNG=new SecureRandom();
    private static final String ALPHABET="ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final Pattern SNAPSHOT=Pattern.compile("[-.,0-9]{8,300}");
    static String invite(){
        StringBuilder s=new StringBuilder();
        for(int i=0;i<24;i++)s.append(ALPHABET.charAt(RNG.nextInt(32)));
        return s.toString();
    }
    static boolean valid(String code){return code!=null&&code.matches("[A-HJ-NP-Z2-9]{24}");}
    private final String topic;
    private final SecretKeySpec key;
    final long id;
    private long sequence;
    private volatile boolean closed;
    private Thread worker;
    private volatile String status="Подключаемся…", remote="", local="";
    private volatile long lastUpdate;
    private final Map<Long,Member> members=new LinkedHashMap<>();
    private static final class Member {
        long seen,session,seq,stamp;
        String body;
    }
    private final long session=RNG.nextLong();
    private static long now(){return System.nanoTime()/1000000;}
    private static byte[] derive(String domain,String code){
        try{return MessageDigest.getInstance("SHA-256").digest(
            ("terraone/sever/v1/"+domain+"/"+code).getBytes(StandardCharsets.US_ASCII));}
        catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
    }
    InternetRoom(String code,boolean creating){
        if(!valid(code))throw new IllegalArgumentException();
        id=creating?1:2+(RNG.nextLong()&0xffffffffffffL);
        key=new SecretKeySpec(derive("key",code),"AES");
        topic="terraone/v1/"+Base64.getUrlEncoder().withoutPadding().encodeToString(derive("topic",code));
    }
    byte[] encode(String body,long stamp)throws GeneralSecurityException{
        byte[] iv=new byte[12],data=body.getBytes(StandardCharsets.US_ASCII);
        RNG.nextBytes(iv);
        ByteBuffer clear=ByteBuffer.allocate(32+data.length);
        clear.putLong(id).putLong(session).putLong(++sequence).putLong(stamp).put(data);
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE,key,new GCMParameterSpec(128,iv));
        byte[] encrypted=cipher.doFinal(clear.array());
        return ByteBuffer.allocate(iv.length+encrypted.length).put(iv).put(encrypted).array();
    }
    synchronized void receive(byte[] packet,long clock){
        if(closed||packet.length<68||packet.length>360)return;
        try{
            Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE,key,new GCMParameterSpec(128,packet,0,12));
            ByteBuffer clear=ByteBuffer.wrap(cipher.doFinal(packet,12,packet.length-12));
            long uid=clear.getLong(),sid=clear.getLong(),seq=clear.getLong(),stamp=clear.getLong();
            if(uid==id||uid<1||uid>0x1000000000001L||seq<1||stamp<clock-30000||stamp>clock+30000)return;
            String body=new String(clear.array(),32,clear.remaining(),StandardCharsets.US_ASCII);
            if(!SNAPSHOT.matcher(body).matches())return;
            Member m=members.get(uid);
            if(m==null){
                if(members.size()>=64)return;
                m=new Member();members.put(uid,m);
            }else if(m.session==sid?seq<=m.seq:stamp<=m.stamp)return;
            m.session=sid;m.seq=seq;m.seen=now();m.stamp=stamp;m.body=body;
        }catch(GeneralSecurityException ignored){ /* Invalid or unrelated datagram. */ }
    }
    synchronized String collect(long time){
        StringBuilder out=new StringBuilder();
        for(Iterator<Map.Entry<Long,Member>> i=members.entrySet().iterator();i.hasNext();){
            Map.Entry<Long,Member> pair=i.next();
            Member m=pair.getValue();
            if(time-m.seen>65000){i.remove();continue;}
            if(time-m.seen>4700)continue;
            if(out.length()>0)out.append(';');
            out.append(pair.getKey()).append(':').append(m.body);
        }
        return out.toString();
    }
    String status(){return status;}
    String exchange(String message){
        if(message!=null&&SNAPSHOT.matcher(message).matches()){local=message;lastUpdate=now();}
        return remote;
    }
    void start(){worker=new Thread(this,"Sever-Internet");worker.start();}
    void close(){closed=true;if(worker!=null)worker.interrupt();}
    @Override public void run(){
        int wait=1,endpoint=0;
        while(!closed){
            MqttClient client=null;
            try{
                client=new MqttClient(ENDPOINTS[endpoint],"t1"+Long.toHexString(RNG.nextLong()),new MemoryPersistence());
                client.setTimeToWait(10000);
                MqttConnectOptions options=new MqttConnectOptions();
                options.setCleanSession(true);
                options.setConnectionTimeout(9);
                options.setKeepAliveInterval(15);
                options.setHttpsHostnameVerificationEnabled(true);
                client.connect(options);
                if(closed)break;
                client.subscribe(topic,0,(t,msg)->{
                    if(!msg.isRetained())receive(msg.getPayload(),System.currentTimeMillis());
                });
                status=id==1?"Комната открыта · ждём друга":"В сети · ищем игроков по коду";
                wait=1;
                long lastSent=-1;
                while(!closed&&client.isConnected()){
                    long time=now(),updated=lastUpdate;
                    if(updated!=lastSent&&time-updated<1000&&!local.isEmpty()){
                        client.publish(topic,encode(local,System.currentTimeMillis()),0,false);
                        lastSent=updated;
                    }
                    remote=collect(time);
                    if(!remote.isEmpty())status="Вместе через интернет";
                    else status=id==1?"Комната открыта · ждём друга":"Никого в комнате · проверьте код";
                    Thread.sleep(85);
                }
            }catch(Exception ignored){ /* Mobile connections can change while playing. */ }
            finally{
                remote="";
                if(client!=null){
                    try{client.disconnectForcibly(0,500,true);}catch(Exception ignored){}
                    try{client.close(true);}catch(Exception ignored){}
                }
            }
            if(closed)return;
            endpoint=(endpoint+1)%ENDPOINTS.length;
            status="Сервер недоступен · повтор через "+wait+" с";
            try{Thread.sleep(1000L*wait);}catch(InterruptedException ignored){}
            wait=Math.min(30,wait*2);
        }
    }
}
