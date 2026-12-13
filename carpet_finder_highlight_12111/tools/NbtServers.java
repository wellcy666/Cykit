import java.io.DataOutputStream;
import java.io.FileOutputStream;
import java.util.zip.GZIPOutputStream;

/** 生成一个只有两条服务器的 servers.dat（NBT-GZip），用于开发客户端里测试列表拖动。 */
public class NbtServers {
    public static void main(String[] args) throws Exception {
        String path = args.length > 0 ? args[0] : "run/servers.dat";
        try (DataOutputStream out = new DataOutputStream(
                new GZIPOutputStream(new FileOutputStream(path)))) {
            out.writeByte(10);            // TAG_Compound root
            out.writeUTF("");
            out.writeByte(9);             // TAG_List
            out.writeUTF("servers");
            out.writeByte(10);            // of TAG_Compound
            out.writeInt(2);
            writeServer(out, "测试服A", "a.example.com");
            writeServer(out, "测试服B", "b.example.com");
            out.writeByte(0);             // end root
        }
        System.out.println("wrote " + path);
    }

    private static void writeServer(DataOutputStream out, String name, String ip) throws Exception {
        out.writeByte(8);                 // TAG_String name
        out.writeUTF("name");
        out.writeUTF(name);
        out.writeByte(8);                 // TAG_String ip
        out.writeUTF("ip");
        out.writeUTF(ip);
        out.writeByte(0);                 // end compound
    }
}
