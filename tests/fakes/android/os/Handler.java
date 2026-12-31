package android.os;
import java.util.ArrayList;
public class Handler {
    public final ArrayList<Runnable> timers=new ArrayList<>();
    public boolean post(Runnable task) { task.run(); return true; }
    public boolean postDelayed(Runnable task, long delay) {
        if(delay<500) task.run(); else timers.add(task);
        return true;
    }
}
