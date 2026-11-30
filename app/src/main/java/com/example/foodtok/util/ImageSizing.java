package com.example.foodtok.util;

/**
 * Pure size maths for shrinking photos before upload. Kept free of Android classes so it can be
 * unit tested on the JVM.
 */
public final class ImageSizing {

  private ImageSizing() {
  }

  /**
   * Picks the largest power-of-two decode step that still leaves the image at least
   * {@code maxEdge} pixels on its longest side. Decoding at this step keeps memory low; the exact
   * resize happens afterwards.
   *
   * @param width source width in pixels
   * @param height source height in pixels
   * @param maxEdge target length of the longest side
   * @return a power of two, 1 or more
   */
  public static int computeInSampleSize(int width, int height, int maxEdge) {
    int longest = Math.max(width, height);
    if (maxEdge <= 0 || longest <= maxEdge) {
      return 1;
    }
    int sample = 1;
    while (longest / (sample * 2) >= maxEdge) {
      sample *= 2;
    }
    return sample;
  }

  /**
   * Scales a size down so its longest side is at most {@code maxEdge}, keeping the aspect ratio.
   * Images already small enough are returned unchanged.
   *
   * @param width source width in pixels
   * @param height source height in pixels
   * @param maxEdge maximum length of the longest side
   * @return {@code {width, height}} of the result, each at least 1
   */
  public static int[] fitWithin(int width, int height, int maxEdge) {
    int longest = Math.max(width, height);
    if (maxEdge <= 0 || longest <= maxEdge) {
      return new int[] {width, height};
    }
    double scale = (double) maxEdge / longest;
    int scaledWidth = Math.max(1, (int) Math.round(width * scale));
    int scaledHeight = Math.max(1, (int) Math.round(height * scale));
    return new int[] {scaledWidth, scaledHeight};
  }
}
