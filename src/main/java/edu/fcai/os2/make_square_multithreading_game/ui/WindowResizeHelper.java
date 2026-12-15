package edu.fcai.os2.make_square_multithreading_game.ui;

import java.util.Objects;
import javafx.scene.Cursor;
import javafx.scene.Scene;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.stage.Stage;

/**
 * Adds smooth 8-direction edge and corner resizing (N, S, E, W, NE, NW, SE, SW)
 * to an undecorated JavaFX {@link Stage} using screen-space drag deltas so
 * north/west edge resizing never oscillates across Linux (X11/Wayland), macOS, and Windows.
 */
public final class WindowResizeHelper {

    private static final double EDGE_MARGIN = 6.0;
    private static final double CORNER_MARGIN = 10.0;

    private enum Direction {
        NONE(Cursor.DEFAULT),
        N(Cursor.N_RESIZE),
        S(Cursor.S_RESIZE),
        E(Cursor.E_RESIZE),
        W(Cursor.W_RESIZE),
        NE(Cursor.NE_RESIZE),
        NW(Cursor.NW_RESIZE),
        SE(Cursor.SE_RESIZE),
        SW(Cursor.SW_RESIZE);

        private final Cursor cursor;

        Direction(Cursor cursor) {
            this.cursor = cursor;
        }
    }

    private final Stage stage;
    private final Scene scene;
    private final double minWidth;
    private final double minHeight;

    private boolean maximized;
    private Direction activeDirection = Direction.NONE;
    private boolean resizeCursorApplied;

    private double startScreenX;
    private double startScreenY;
    private double startStageX;
    private double startStageY;
    private double startStageW;
    private double startStageH;

    private WindowResizeHelper(Stage stage, Scene scene, double minWidth, double minHeight) {
        this.stage = Objects.requireNonNull(stage, "stage must not be null");
        this.scene = Objects.requireNonNull(scene, "scene must not be null");
        this.minWidth = Math.max(100.0, minWidth);
        this.minHeight = Math.max(100.0, minHeight);
        attachEventFilters();
    }

    /**
     * Installs 8-direction resizing onto the given undecorated stage and scene.
     *
     * @param stage     target undecorated stage
     * @param scene     scene attached to the stage
     * @param minWidth  minimum allowed window width
     * @param minHeight minimum allowed window height
     * @return installed helper instance for coordinating maximized state
     */
    public static WindowResizeHelper install(Stage stage, Scene scene, double minWidth, double minHeight) {
        return new WindowResizeHelper(stage, scene, minWidth, minHeight);
    }

    public void setMaximized(boolean maximized) {
        this.maximized = maximized;
        if (maximized) {
            this.activeDirection = Direction.NONE;
            clearResizeCursor();
        }
    }

    public boolean isMaximized() {
        return this.maximized;
    }

    public boolean isResizing() {
        return this.activeDirection != Direction.NONE;
    }

    public boolean isInResizeZone(MouseEvent event) {
        if (this.maximized || event == null) {
            return false;
        }
        return detectDirection(event.getSceneX(), event.getSceneY(), scene.getWidth(), scene.getHeight())
                != Direction.NONE;
    }

    private void attachEventFilters() {
        scene.addEventFilter(MouseEvent.MOUSE_MOVED, this::handleMouseMoved);
        scene.addEventFilter(MouseEvent.MOUSE_PRESSED, this::handleMousePressed);
        scene.addEventFilter(MouseEvent.MOUSE_DRAGGED, this::handleMouseDragged);
        scene.addEventFilter(MouseEvent.MOUSE_RELEASED, this::handleMouseReleased);
        scene.addEventFilter(MouseEvent.MOUSE_EXITED, this::handleMouseExited);
    }

    private void handleMouseMoved(MouseEvent event) {
        if (maximized) {
            clearResizeCursor();
            return;
        }
        Direction dir = detectDirection(event.getSceneX(), event.getSceneY(), scene.getWidth(), scene.getHeight());
        if (dir != Direction.NONE) {
            scene.setCursor(dir.cursor);
            resizeCursorApplied = true;
        } else {
            clearResizeCursor();
        }
    }

    private void handleMouseExited(MouseEvent event) {
        if (activeDirection == Direction.NONE) {
            clearResizeCursor();
        }
    }

    private void handleMousePressed(MouseEvent event) {
        if (maximized || event.getButton() != MouseButton.PRIMARY) {
            return;
        }
        Direction dir = detectDirection(event.getSceneX(), event.getSceneY(), scene.getWidth(), scene.getHeight());
        if (dir == Direction.NONE) {
            return;
        }
        activeDirection = dir;
        startScreenX = event.getScreenX();
        startScreenY = event.getScreenY();
        startStageX = stage.getX();
        startStageY = stage.getY();
        startStageW = stage.getWidth();
        startStageH = stage.getHeight();
        scene.setCursor(dir.cursor);
        resizeCursorApplied = true;
        event.consume();
    }

    private void handleMouseDragged(MouseEvent event) {
        if (activeDirection == Direction.NONE) {
            return;
        }

        double dx = event.getScreenX() - startScreenX;
        double dy = event.getScreenY() - startScreenY;

        double newX = startStageX;
        double newY = startStageY;
        double newW = startStageW;
        double newH = startStageH;

        switch (activeDirection) {
            case E -> newW = Math.max(minWidth, startStageW + dx);
            case S -> newH = Math.max(minHeight, startStageH + dy);
            case SE -> {
                newW = Math.max(minWidth, startStageW + dx);
                newH = Math.max(minHeight, startStageH + dy);
            }
            case W -> {
                double rawW = startStageW - dx;
                if (rawW >= minWidth) {
                    newW = rawW;
                    newX = startStageX + dx;
                } else {
                    newW = minWidth;
                    newX = startStageX + (startStageW - minWidth);
                }
            }
            case N -> {
                double rawH = startStageH - dy;
                if (rawH >= minHeight) {
                    newH = rawH;
                    newY = startStageY + dy;
                } else {
                    newH = minHeight;
                    newY = startStageY + (startStageH - minHeight);
                }
            }
            case NE -> {
                newW = Math.max(minWidth, startStageW + dx);
                double rawH = startStageH - dy;
                if (rawH >= minHeight) {
                    newH = rawH;
                    newY = startStageY + dy;
                } else {
                    newH = minHeight;
                    newY = startStageY + (startStageH - minHeight);
                }
            }
            case SW -> {
                double rawW = startStageW - dx;
                if (rawW >= minWidth) {
                    newW = rawW;
                    newX = startStageX + dx;
                } else {
                    newW = minWidth;
                    newX = startStageX + (startStageW - minWidth);
                }
                newH = Math.max(minHeight, startStageH + dy);
            }
            case NW -> {
                double rawW = startStageW - dx;
                if (rawW >= minWidth) {
                    newW = rawW;
                    newX = startStageX + dx;
                } else {
                    newW = minWidth;
                    newX = startStageX + (startStageW - minWidth);
                }
                double rawH = startStageH - dy;
                if (rawH >= minHeight) {
                    newH = rawH;
                    newY = startStageY + dy;
                } else {
                    newH = minHeight;
                    newY = startStageY + (startStageH - minHeight);
                }
            }
            case NONE -> {
                return;
            }
        }

        if (newX != stage.getX()) {
            stage.setX(newX);
        }
        if (newY != stage.getY()) {
            stage.setY(newY);
        }
        if (newW != stage.getWidth()) {
            stage.setWidth(newW);
        }
        if (newH != stage.getHeight()) {
            stage.setHeight(newH);
        }

        event.consume();
    }

    private void handleMouseReleased(MouseEvent event) {
        if (activeDirection == Direction.NONE) {
            return;
        }
        activeDirection = Direction.NONE;
        Direction dir = maximized
                ? Direction.NONE
                : detectDirection(event.getSceneX(), event.getSceneY(), scene.getWidth(), scene.getHeight());
        if (dir != Direction.NONE) {
            scene.setCursor(dir.cursor);
            resizeCursorApplied = true;
        } else {
            clearResizeCursor();
        }
        event.consume();
    }

    private void clearResizeCursor() {
        if (resizeCursorApplied) {
            scene.setCursor(Cursor.DEFAULT);
            resizeCursorApplied = false;
        }
    }

    private static Direction detectDirection(double x, double y, double width, double height) {
        if (width <= 0 || height <= 0) {
            return Direction.NONE;
        }

        boolean nearLeftCorner = x <= CORNER_MARGIN;
        boolean nearRightCorner = x >= width - CORNER_MARGIN;
        boolean nearTopCorner = y <= CORNER_MARGIN;
        boolean nearBottomCorner = y >= height - CORNER_MARGIN;

        if (nearLeftCorner && nearTopCorner) {
            return Direction.NW;
        }
        if (nearRightCorner && nearTopCorner) {
            return Direction.NE;
        }
        if (nearLeftCorner && nearBottomCorner) {
            return Direction.SW;
        }
        if (nearRightCorner && nearBottomCorner) {
            return Direction.SE;
        }

        boolean onLeft = x <= EDGE_MARGIN;
        boolean onRight = x >= width - EDGE_MARGIN;
        boolean onTop = y <= EDGE_MARGIN;
        boolean onBottom = y >= height - EDGE_MARGIN;

        if (onTop) {
            return Direction.N;
        }
        if (onBottom) {
            return Direction.S;
        }
        if (onLeft) {
            return Direction.W;
        }
        if (onRight) {
            return Direction.E;
        }
        return Direction.NONE;
    }
}
