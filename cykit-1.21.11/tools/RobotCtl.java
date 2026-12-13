import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.Toolkit;
import java.awt.event.InputEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * 简易桌面操作器，用来在开发客户端里做真实的鼠标拖动测试。
 * 用法：java RobotCtl.java shot out.png click 100 200 drag 100 300 100 420 move 10 10 delay 500
 */
public class RobotCtl {
    public static void main(String[] args) throws Exception {
        Robot r = new Robot();
        r.setAutoDelay(20);
        int i = 0;
        while (i < args.length) {
            String cmd = args[i++];
            switch (cmd) {
                case "shot" -> {
                    String path = args[i++];
                    Rectangle screen = new Rectangle(Toolkit.getDefaultToolkit().getScreenSize());
                    BufferedImage img = r.createScreenCapture(screen);
                    ImageIO.write(img, "png", new File(path));
                    System.out.println("shot " + path + " " + img.getWidth() + "x" + img.getHeight());
                }
                case "move" -> {
                    int x = Integer.parseInt(args[i++]);
                    int y = Integer.parseInt(args[i++]);
                    r.mouseMove(x, y);
                    System.out.println("move " + x + "," + y);
                }
                case "click" -> {
                    int x = Integer.parseInt(args[i++]);
                    int y = Integer.parseInt(args[i++]);
                    r.mouseMove(x, y);
                    r.delay(200);
                    r.mousePress(InputEvent.BUTTON1_DOWN_MASK);
                    r.delay(90);
                    r.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
                    r.delay(400);
                    System.out.println("click " + x + "," + y);
                }
                case "drag" -> {
                    int x1 = Integer.parseInt(args[i++]);
                    int y1 = Integer.parseInt(args[i++]);
                    int x2 = Integer.parseInt(args[i++]);
                    int y2 = Integer.parseInt(args[i++]);
                    int steps = 24;
                    r.mouseMove(x1, y1);
                    r.delay(300);
                    r.mousePress(InputEvent.BUTTON1_DOWN_MASK);
                    r.delay(250);
                    for (int s = 1; s <= steps; s++) {
                        r.mouseMove(x1 + (x2 - x1) * s / steps, y1 + (y2 - y1) * s / steps);
                        r.delay(35);
                    }
                    r.delay(300);
                    r.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
                    r.delay(500);
                    System.out.println("drag " + x1 + "," + y1 + " -> " + x2 + "," + y2);
                }
                case "delay" -> {
                    int ms = Integer.parseInt(args[i++]);
                    r.delay(ms);
                }
                case "key" -> {
                    int code = Integer.parseInt(args[i++]);
                    r.keyPress(code);
                    r.delay(60);
                    r.keyRelease(code);
                    r.delay(400);
                    System.out.println("key " + code);
                }
                default -> System.out.println("unknown " + cmd);
            }
        }
    }
}
