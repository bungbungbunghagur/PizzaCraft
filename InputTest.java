import java.awt.Robot;
import java.awt.event.KeyEvent;

public class InputTest {
    public static void main(String[] args) throws Exception {
        Robot r = new Robot();
        r.setAutoDelay(50);
        Thread.sleep(1200);
        // Mach run: Ctrl + W
        r.keyPress(KeyEvent.VK_CONTROL);
        r.keyPress(KeyEvent.VK_W);
        Thread.sleep(2500);
        // Mach jump (long jump)
        r.keyPress(KeyEvent.VK_SPACE);
        Thread.sleep(250);
        r.keyRelease(KeyEvent.VK_SPACE);
        Thread.sleep(1400);
        // Roll while dashing
        r.keyPress(KeyEvent.VK_SHIFT);
        Thread.sleep(1000);
        r.keyRelease(KeyEvent.VK_SHIFT);
        Thread.sleep(700);
        // Stop dashing, grab, taunt
        r.keyRelease(KeyEvent.VK_W);
        r.keyRelease(KeyEvent.VK_CONTROL);
        Thread.sleep(500);
        r.keyPress(KeyEvent.VK_R);
        Thread.sleep(100);
        r.keyRelease(KeyEvent.VK_R);
        Thread.sleep(700);
        r.keyPress(KeyEvent.VK_V);
        Thread.sleep(100);
        r.keyRelease(KeyEvent.VK_V);
        Thread.sleep(900);
        // Second Mach burst + crouch jump
        r.keyPress(KeyEvent.VK_CONTROL);
        r.keyPress(KeyEvent.VK_W);
        Thread.sleep(2200);
        r.keyPress(KeyEvent.VK_SPACE);
        Thread.sleep(200);
        r.keyRelease(KeyEvent.VK_SPACE);
        Thread.sleep(600);
        r.keyRelease(KeyEvent.VK_W);
        r.keyRelease(KeyEvent.VK_CONTROL);
        System.out.println("input sent");
    }
}
