package nl.cycle365.hr;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;

final class BoardView extends View {
    private final BoardRenderer renderer;

    BoardView(Context c) {
        super(c);
        renderer = new BoardRenderer(BoardRenderer.font(c), "No runners yet");
    }

    @Override protected void onDraw(Canvas canvas) {
        renderer.draw(canvas, getWidth(), getHeight(), HrHub.get(getContext()).tiles());
    }
}
