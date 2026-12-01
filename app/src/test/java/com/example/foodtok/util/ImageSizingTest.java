package com.example.foodtok.util;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Tests for {@link ImageSizing}. */
public class ImageSizingTest {

  @Test
  public void inSampleSize_smallImage_isOne() {
    assertEquals(1, ImageSizing.computeInSampleSize(1000, 800, 1440));
  }

  @Test
  public void inSampleSize_exactlyMax_isOne() {
    assertEquals(1, ImageSizing.computeInSampleSize(1440, 1080, 1440));
  }

  @Test
  public void inSampleSize_iphone12mp_isTwo() {
    // 4032 / 2 = 2016 >= 1440, 4032 / 4 = 1008 < 1440
    assertEquals(2, ImageSizing.computeInSampleSize(4032, 3024, 1440));
  }

  @Test
  public void inSampleSize_hugePortrait_usesLongestSide() {
    // 8000 / 4 = 2000 >= 1440, 8000 / 8 = 1000 < 1440
    assertEquals(4, ImageSizing.computeInSampleSize(3000, 8000, 1440));
  }

  @Test
  public void fitWithin_smallImage_unchanged() {
    assertArrayEquals(new int[] {800, 600}, ImageSizing.fitWithin(800, 600, 1440));
  }

  @Test
  public void fitWithin_landscape_capsWidth() {
    assertArrayEquals(new int[] {1440, 1080}, ImageSizing.fitWithin(2016, 1512, 1440));
  }

  @Test
  public void fitWithin_portrait_capsHeight() {
    assertArrayEquals(new int[] {1080, 1440}, ImageSizing.fitWithin(1512, 2016, 1440));
  }

  @Test
  public void fitWithin_extremeStrip_neverZero() {
    int[] size = ImageSizing.fitWithin(10000, 1, 1440);
    assertEquals(1440, size[0]);
    assertEquals(1, size[1]);
  }
}
