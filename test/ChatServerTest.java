import com.codtech.chat.ChatServer;
import java.io.*;
import java.net.Socket;

/** Starts a real server and two socket clients, then checks the protocol. */
public class ChatServerTest {
    static int passed = 0, failed = 0;

    static void check(String what, boolean ok) {
        if (ok) { passed++; System.out.println("PASS  " + what); }
        else    { failed++; System.out.println("FAIL  " + what); }
    }

    static class Client {
        final Socket s; final BufferedReader in; final PrintWriter out;
        Client(int port) throws IOException {
            s = new Socket("localhost", port);
            s.setSoTimeout(3000);
            in = new BufferedReader(new InputStreamReader(s.getInputStream(), "UTF-8"));
            out = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), "UTF-8"), true);
        }
        String read() throws IOException { return in.readLine(); }
        /** Reads lines until one contains 'text' (or timeout). */
        boolean waitFor(String text) {
            try { String l; while ((l = in.readLine()) != null) if (l.contains(text)) return true; }
            catch (IOException e) { }
            return false;
        }
    }

    public static void main(String[] args) throws Exception {
        int port = 5055;
        ChatServer server = new ChatServer(port);
        new Thread(() -> { try { server.start(); } catch (IOException e) { } }).start();
        while (!server.isRunning()) Thread.sleep(50);

        Client a = new Client(port);
        check("server asks for name", "NAME?".equals(a.read()));
        a.out.println("x");                       check("too short name -> INVALID", "INVALID".equals(a.read()));
        a.out.println("bad name!");               check("bad characters -> INVALID", "INVALID".equals(a.read()));
        a.out.println("alice");                   check("valid name -> OK", "OK".equals(a.read()));

        Client b = new Client(port);
        b.read();
        b.out.println("alice");                   check("duplicate name -> TAKEN", "TAKEN".equals(b.read()));
        b.out.println("bob");                     check("second user -> OK", "OK".equals(b.read()));

        check("alice sees bob joined", a.waitFor("bob joined"));
        check("user list updated", a.waitFor("USERS|") );

        a.out.println("hello everyone");
        check("bob receives broadcast", b.waitFor("alice: hello everyone"));

        b.out.println("/pm alice secret");
        check("alice receives private message", a.waitFor("(private) bob: secret"));
        b.out.println("/pm nobody hi");
        check("pm to offline user reports error", b.waitFor("not online"));

        b.out.println("/quit");
        check("alice sees bob left", a.waitFor("bob left"));

        a.out.println("/quit");
        server.stop();
        System.out.println("\nPassed: " + passed + "  Failed: " + failed);
        System.exit(failed > 0 ? 1 : 0);
    }
}
