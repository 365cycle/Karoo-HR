package nl.cycle365.hr;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The full-screen board: every runner on one page. */
public final class BoardActivity extends Activity {
    private final Handler handler = new Handler();
    private BoardView board;
    private TextView problem;

    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            String p = HrHub.get(BoardActivity.this).problem();
            problem.setVisibility(p == null ? View.GONE : View.VISIBLE);
            problem.setText(p == null ? "" : p);
            board.invalidate();
            handler.postDelayed(this, 500);
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        problem = Ui.text(this, "", 24, 0xFFFDC84C);
        problem.setGravity(Gravity.CENTER);
        column.addView(problem);
        board = new BoardView(this);
        column.addView(board, new LinearLayout.LayoutParams(Ui.MATCH, 0, 1));
        TextView brand = Ui.text(this, "365cycle.nl\n" + Ui.version(this), 22, 0xFFC8C8C8);
        brand.setGravity(Gravity.CENTER);
        column.addView(brand, new LinearLayout.LayoutParams(Ui.MATCH, Ui.px(this, 122)));

        FrameLayout root = new FrameLayout(this);
        root.addView(column);
        setContentView(root);
        Ui.corner(this, root, true, R.drawable.ic_back, "Minimise", new View.OnClickListener() {
            @Override public void onClick(View v) { moveTaskToBack(true); }
        });
        Ui.corner(this, root, false, R.drawable.ic_runners, "Runners", new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(BoardActivity.this, RunnersActivity.class));
            }
        });
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, 1);
    }

    @Override public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        HrHub.get(this).retryScan();
    }

    @Override protected void onStart() {
        super.onStart();
        HrHub.get(this).acquire(this);
        refresh.run();
    }

    @Override protected void onStop() {
        handler.removeCallbacks(refresh);
        HrHub.get(this).release(this);
        super.onStop();
    }
}
