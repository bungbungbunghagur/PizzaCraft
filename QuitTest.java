import java.awt.Robot;
import java.awt.event.KeyEvent;

public class QuitTest {
    public static void main(String[] args) throws Exception {
        Robot r = new Robot();
        r.setAutoDelay(120);
        r.keyPress(KeyEvent.VK_ESCAPE);
        r.keyRelease(KeyEvent.VK_ESCAPE);
        Thread.sleep(900);
        for (int i = 0; i < 6; i++) {
            r.keyPress(KeyEvent.VK_TAB);
            r.keyRelease(KeyEvent.VK_TAB);
            Thread.sleep(200);
        }
        r.keyPress(KeyEvent.VK_ENTER);
        r.keyRelease(KeyEvent.VK_ENTER);
        Thread.sleep(2500);
        System.out.println("quit keys sent");
    }
}
