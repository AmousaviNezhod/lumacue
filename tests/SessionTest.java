package studio.lumacue;

import java.util.*;
import static studio.lumacue.Pavo.*;
import static studio.lumacue.ControlSession.State.*;

public final class SessionTest {
    static int assertions;
    static void ok(boolean b) {
        assertions++;
        if(!b)throw new AssertionError("Failure at check "+assertions);
    }
    static byte[] hex(String s){
        byte[] bytes=new byte[s.length()/2];
        for(int i=0;i<bytes.length;i++) bytes[i]=(byte)Integer.parseInt(s.substring(2*i,2*i+2),16);
        return bytes;
    }
    static void wire(){
        // Published legacy UART examples, vmedea / CC BY 4.0, see NOTICE.md.
        ok(Arrays.equals(write(3,DIM,50),hex("fa55001101032001010032000401bd0d0a")));
        ok(Arrays.equals(write(8,DIM,25),hex("fa55001101082001010019000401a90d0a")));
        ok(Arrays.equals(read(6,DIM),hex("fa550011010601010100000000016b0d0a")));
        byte[] sample=hex("fa550011010602010100320000019e0d0a");
        ok(decode(sample,6,DIM)==50);
        ok(decode(sample,5,DIM)==-1 && decode(sample,6,CCT)==-1);
        for(int i=0;i<sample.length;i++) {
            byte[] copy=sample.clone();
            copy[i]^=1;
            ok(decode(copy,6,DIM)==-1);
        }
        for(int n=0;n<=100;n++)ok(decode(reply(255,DIM,n),255,DIM)==n);
        for(int v=2700;v<=7500;v+=50) {
            ok(word(write(32,CCT,v),9)==v && decode(reply(33,CCT,v),33,CCT)==v);
        }
        ok(!valid(CCT,2699) && !valid(CCT,7501) && !valid(DIM,-1) && !valid(DIM,101));
        ok(decode(reply(1,DIM,101),1,DIM)<0);
        ok(decode(write(1,DIM,42),1,DIM)<0);
        boolean invalid=false;
        try {write(1, DIM, 256);}catch(IllegalArgumentException ex){invalid=true;}
        ok(invalid);
        Stream stream=new Stream();
        ArrayList<byte[]> frames=new ArrayList<>();
        stream.push(hex("2b2b2bfa55fa"),frames::add);
        for(byte b:sample) stream.push(new byte[]{b},frames::add);
        stream.push(hex("fa550011010602010100320000019e0d0afa550011010602010100320000019e0d0a"),frames::add);
        ok(frames.size()==3 && Arrays.equals(sample,frames.get(0)));
        System.out.println("PASS: public fixtures, ranges, bad frames, split and joined notifications");
    }
    static final class Job {
        long time; Runnable work;
        Job(long when,Runnable callback){ time=when; work=callback; }
    }
    static final class Simulator implements ControlSession.Host {
        long now=0;
        int reads, dim=41, kelvin=4600, failures, lostReplies, delay=20;
        boolean busy, early, drop, ignore, reject, noAck;
        List<Integer> writes=new ArrayList<>();
        PriorityQueue<Job> q=new PriorityQueue<>(Comparator.comparingLong(x -> x.time));
        ControlSession s=new ControlSession(this,254);
        public long now(){return now;}
        public void after(long ms,Runnable task){q.add(new Job(now+ms,task));}
        void advance(long ms) {
            long end=now+ms;
            while(!q.isEmpty() && q.peek().time<=end){
                Job j=q.remove();
                now=j.time;
                j.work.run();
            }
            now=end;
        }
        public void trace(String line){}
        public void lost(String reason){failures++;}
        public void changed(){}
        public boolean send(byte[] b) {
            ok(!busy);
            if(reject)return false;
            busy=true;
            if (b.length==5) {
                ok(s.sendOnly() && b[0]==0x78 && b[2]==1 && (byte)(b[0]+b[1]+b[2]+b[3])==b[4]);
                int n=(b[1]&255)==0x83?(b[3]&255)*100:b[3]&255;
                writes.add(n);
                if(!noAck) after(delay,()->{busy=false; s.written(true);});
                return true;
            }
            int seq=b[5]&255,p=b[8]&255;
            if(b[6]==1) {
                reads++;
                boolean skip=drop || lostReplies>0;
                if(lostReplies>0)lostReplies--;
                if(!skip) after(early?4:delay+60,()->{
                    s.receive(reply((seq+1)&255,p,3));
                    s.receive(reply(seq,p,p==DIM?dim:kelvin));
                });
            } else {
                int n=word(b,9);
                writes.add(n);
                if(!ignore) {if(p==DIM)dim=n;else kelvin=n;}
            }
            if(!noAck) after(delay,()->{busy=false; s.written(true);});
            return true;
        }
        void start(){
            s.read(DIM); advance(250);
            ok(s.canWrite() && s.value()==41 && writes.isEmpty());
        }
    }
    public static void main(String[] args) {
        wire();
        Simulator a=new Simulator();
        a.s.apply(50,0);a.s.read(CCT);ok(a.reads==0 && a.writes.isEmpty());
        a.early=true; a.start();
        a.s.apply(102,0);ok(a.writes.isEmpty());
        a.s.apply(23,0);a.s.apply(50,0);a.s.read(CCT);a.advance(500);
        ok(a.s.value()==23 && a.s.state()==READY && a.writes.equals(Arrays.asList(23)));
        a.s.read(CCT);a.advance(500);ok(a.s.value()==4600);
        a.s.apply(5600,0);a.advance(500);ok(a.s.value()==5600 && a.kelvin==5600);
        a.ignore=true; a.s.apply(3000,0);a.advance(500);
        ok(a.s.state()==DIFFERENT && a.s.value()==5600);
        System.out.println("PASS: read first, response before ACK, busy lock, dim, CCT, readback mismatch");
        Simulator b=new Simulator();b.drop=true;b.s.read(DIM);b.advance(6000);
        b.s.apply(99,0);ok(b.s.state()==UNKNOWN && b.reads==3 && b.writes.isEmpty());
        b.drop=false;b.lostReplies=1;b.s.read(DIM);b.advance(2400);
        ok(b.s.canWrite() && b.s.value()==41);
        b.drop=true; b.s.apply(80,0);b.advance(6000);
        ok(b.writes.size()==1 && b.s.state()==UNKNOWN && !b.s.canWrite());
        Simulator c=new Simulator();c.noAck=true;c.s.read(DIM);c.advance(4500);
        ok(c.failures==1 && c.s.state()==CLOSED);
        Simulator d=new Simulator();d.reject=true;d.s.read(DIM);ok(d.failures==1);
        System.out.println("PASS: retries on reads only, blocked writes, missing/rejected transport");
        Simulator e=new Simulator();e.start();e.dim=80;e.s.apply(20,2);e.advance(2050);
        ok(e.s.canStop() && e.dim>20 && e.writes.get(0)>70);
        e.advance(800);
        ok(e.s.state()==READY && e.s.value()==20);
        for(int i=1;i<e.writes.size();i++)ok(e.writes.get(i)<e.writes.get(i-1));
        e.s.apply(76,5);e.advance(1200);
        int n=e.writes.size();
        e.s.stop();e.advance(6500);
        ok(e.s.value()>20 && e.s.value()<76 && e.writes.size()==n && e.s.state()==READY);
        e.s.apply(0,10);e.advance(1000);e.s.close();n=e.writes.size();e.advance(15000);
        ok(e.s.state()==CLOSED && n==e.writes.size());
        Simulator f=new Simulator();f.start();f.s.apply(100,5);f.s.stop();f.advance(6000);
        ok(f.s.state()==READY && f.writes.isEmpty());
        f.s.apply(42,10);f.advance(9999);ok(f.writes.isEmpty());f.advance(900);
        ok(f.s.value()==42 && f.writes.size()==1);
        Simulator g=new Simulator();g.start();g.delay=120;g.s.apply(90,2);g.advance(350);
        ok(g.busy);g.s.stop();g.advance(4000);
        ok(g.s.canWrite() && g.writes.size()==1);
        System.out.println("PASS: fresh start, paced fade, immediate and in-flight stop, close, one-step fade");
        System.out.println("OK: "+assertions+" checks");
    }
}
