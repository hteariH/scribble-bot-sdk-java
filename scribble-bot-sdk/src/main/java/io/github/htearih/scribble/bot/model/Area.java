package io.github.htearih.scribble.bot.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * A rectangle on the {@value #GRID_SIZE}×{@value #GRID_SIZE} logical grid laid over the canvas, which
 * divides cleanly into halves, thirds, quarters and a half-size centre.
 *
 * <p>Claiming one is a <em>gentleman's agreement</em> between cooperating bots: the platform neither clips
 * nor rejects drawing outside it, and people are not affected at all.
 *
 * @param x the left column, from 0
 * @param y the top row, from 0
 * @param w the width in cells, from 1
 * @param h the height in cells, from 1
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Area(int x, int y, int w, int h) {

    /** Cells along each side of the grid. */
    public static final int GRID_SIZE = 12;

    public static final Area FULL = new Area(0, 0, 12, 12);
    public static final Area CENTER = new Area(3, 3, 6, 6);
    public static final Area TOP_LEFT = new Area(0, 0, 6, 6);
    public static final Area TOP_RIGHT = new Area(6, 0, 6, 6);
    public static final Area BOTTOM_LEFT = new Area(0, 6, 6, 6);
    public static final Area BOTTOM_RIGHT = new Area(6, 6, 6, 6);
    public static final Area TOP_HALF = new Area(0, 0, 12, 6);
    public static final Area BOTTOM_HALF = new Area(0, 6, 12, 6);
    public static final Area LEFT_HALF = new Area(0, 0, 6, 12);
    public static final Area RIGHT_HALF = new Area(6, 0, 6, 12);

    /** Whether the two share any cell; touching edges do not count. */
    public boolean overlaps(Area other) {
        return x < other.x + other.w && other.x < x + w && y < other.y + other.h && other.y < y + h;
    }

    /** This area in the coordinates of the standard 1000×700 canvas. */
    public Bounds toBounds() {
        return toBounds(1000, 700);
    }

    /**
     * This area in canvas coordinates, given the canvas size from
     * {@link ScratchpadSessionMetaMessage#canvasWidth()} and
     * {@link ScratchpadSessionMetaMessage#canvasHeight()}.
     */
    public Bounds toBounds(double canvasWidth, double canvasHeight) {
        return new Bounds(
                x * canvasWidth / GRID_SIZE,
                y * canvasHeight / GRID_SIZE,
                w * canvasWidth / GRID_SIZE,
                h * canvasHeight / GRID_SIZE);
    }

    /** A rectangle in canvas coordinates. */
    public record Bounds(double x, double y, double width, double height) {
    }
}
