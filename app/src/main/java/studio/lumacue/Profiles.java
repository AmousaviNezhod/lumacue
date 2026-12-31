package studio.lumacue;

import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/** Advertisement hints never authorize a command. Verify a selected service separately. */
final class Profiles {
    static final UUID SNL = UUID.fromString("69400001-b5a3-f393-e0a9-e50e24dcca99");
    static final UUID SNL_CONTROL = UUID.fromString("69400002-b5a3-f393-e0a9-e50e24dcca99");
    private static final Pattern NAN = Pattern.compile("NANLITE|NANLINK|NANGUANG|NANLUX|PAVO|FORZA|ALIEN|EVOKE|DYN(O|ASUN)|COMPAC|LITOLITE|MIXPANEL|PIXELTUBE|VELA|(^|[^A-Z])(NL|NG|FS|FC|FL|TK|SA|WS)[ _.-]*[0-9]");
    private static final Pattern OTHER = Pattern.compile("NEEWER|APUTURE|AMARAN|SIDUS|GODOX|KNOWLED|ZHIYUN|MOLUS|ASTERA|ARRI |SKYPANEL|TITAN TUBE|LITEMAT|LITEPANELS|SMALLRIG|COLBOR|ULANZI|LUME CUBE|LED LIGHT|RGB LIGHT|BLEDOM");
    static boolean legacy(String name) {
        return name.toUpperCase(Locale.ROOT).replaceAll("[ ._-]","")
                .matches("(NEEWER)?SNL(480|530|660|960|1320|1920)");
    }
    static String hint(String name, boolean uart, boolean mesh, boolean nw) {
        if(uart)return "UART candidate";
        if(nw || legacy(name))return "NEEWER candidate";
        String upper=name.toUpperCase(Locale.ROOT);
        if(NAN.matcher(upper).find())return mesh?"Possible light · Mesh":"Possible light";
        if(mesh)return "Bluetooth Mesh";
        return OTHER.matcher(upper).find()?"Possible light":"";
    }
    static boolean validSnl(int param,int v) {
        return param==Pavo.DIM ? v>=0 && v<=100 :
                param==Pavo.CCT && v>=3200 && v<=5600 && v%100==0;
    }
    static byte[] snlFrame(int param,int v) {
        if(!validSnl(param,v))throw new IllegalArgumentException("Invalid SNL level");
        int tag=param==Pavo.DIM?0x82:0x83, data=param==Pavo.DIM?v:v/100;
        return new byte[]{0x78,(byte)tag,1,(byte)data,(byte)(0x78+tag+1+data)};
    }
}
