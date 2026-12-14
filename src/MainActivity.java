package app.threelocations.demo;

import android.app.Activity;
import android.os.Bundle;
import android.widget.Button;
import android.widget.FrameLayout;
import android.view.Gravity;

public final class MainActivity extends Activity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        Counter counter = new Counter();
        Button button = new Button(this);
        button.setAllCaps(false);
        button.setText(counter.label());
        button.setOnClickListener(view -> {
            counter.increment();
            button.setText(counter.label());
        });
        FrameLayout root = new FrameLayout(this);
        root.addView(button, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        setContentView(root);
    }
}
