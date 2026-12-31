package studio.lumacue;

import static studio.lumacue.Pavo.*;
import static studio.lumacue.SessionTest.*;
import static studio.lumacue.ControlSession.State.*;
import java.util.*;

public class LiveTest {
    public static void main(String[] args) {
        Simulator h=new Simulator();
        h.s.live(80); h.advance(300);
        ok(h.writes.isEmpty());
        h.start();
        h.s.live(41);h.advance(1500);ok(h.writes.isEmpty());
        h.s.live(23); h.advance(2);
        ok(h.writes.equals(Arrays.asList(23)) && h.s.interactive());
        for(int i=25;i<=90;i++) h.s.live(i);
        h.advance(90);
        ok(h.writes.size()==1);
        h.advance(130);
        ok(h.writes.equals(Arrays.asList(23,90)));
        h.advance(420);
        ok(h.s.value()==90 && h.s.state()==READY && h.reads==2);
        h.s.live(48); h.advance(350); // Confirmation in flight
        h.s.live(75); h.s.live(61);
        h.advance(900);
        ok(h.s.value()==61 && h.s.state()==READY && !h.writes.contains(75));
        h.s.read(CCT); h.advance(140);
        h.s.live(3500);
        h.advance(5);
        h.s.live(5500);
        h.s.live(8000);
        h.advance(1000);
        ok(h.kelvin==5500 && h.s.value()==5500);
        h.s.read(DIM); h.advance(160);
        h.s.live(78);h.advance(50);h.s.live(62);h.s.close();h.advance(6000);
        ok(h.dim==78 && h.s.state()==CLOSED && !h.s.interactive());
        Simulator n=new Simulator(); n.start(); n.drop=true;
        n.s.live(88); n.advance(450); n.s.live(20); n.advance(6100);
        ok(n.s.state()==UNKNOWN && !n.s.interactive() && n.writes.size()==1);
        Simulator slow=new Simulator();slow.start();slow.delay=340;
        for(int i=0;i<200;i++){
            slow.s.live(i%101);
            slow.advance(12);
        }
        slow.advance(3000);
        ok(slow.s.value()==98 && slow.writes.size()<10);
        Simulator fade=new Simulator();fade.start();
        fade.s.apply(100,2);fade.s.live(25);fade.advance(3000);
        ok(fade.s.value()==100);
        for(String name:new String[]{"..NL 004 00000A","NANLINK","Forza 300B II","FC-500B","FS300B","PavoSlim","Alien 300C","NEEWER-SNL530","amaran"})
            ok(!Profiles.hint(name,false,false,false).isEmpty());
        ok(Profiles.hint("",false,false,false).isEmpty());
        ok(Profiles.hint("",true,false,false).contains("UART"));
        ok(Profiles.hint("",false,true,false).contains("Mesh"));
        ok(Profiles.legacy("NEEWER-SNL660") && Profiles.legacy("SNL-530"));
        ok(!Profiles.legacy("NEEWER-RGB660") && !Profiles.legacy("SNL660Pro"));
        ok(Arrays.equals(Profiles.snlFrame(DIM,50),hex("788201322d")));
        ok(Arrays.equals(Profiles.snlFrame(CCT,5600),hex("7883013834")));
        ok(!Profiles.validSnl(CCT,5650) && !Profiles.validSnl(CCT,3250));
        Simulator snl=new Simulator();
        snl.s=new ControlSession(snl,9,true);
        snl.s.read(DIM); snl.advance(500);
        ok(snl.s.interactive() && snl.s.value()==-1 && snl.writes.isEmpty());
        snl.s.apply(82,5); snl.advance(7000);
        ok(snl.writes.isEmpty());
        snl.s.live(0);snl.advance(25);snl.s.live(44);snl.s.live(55);
        snl.advance(500);
        ok(snl.s.value()==55 && snl.writes.equals(Arrays.asList(0,55)) && snl.reads==0);
        snl.s.read(CCT);
        ok(snl.s.value()==-1);
        snl.s.live(3000);snl.s.live(3210);snl.s.live(4500);snl.advance(500);
        ok(snl.s.value()==4500 && snl.writes.equals(Arrays.asList(0,55,4500)));
        snl.s.read(DIM);
        ok(snl.s.value()==55 && snl.reads==0);
        System.out.println("PASS: live drag coalescing, pending read, disconnect, timeouts, profile recognition, SNL frames");
        System.out.println("OK: "+assertions+" live checks");
    }
}
