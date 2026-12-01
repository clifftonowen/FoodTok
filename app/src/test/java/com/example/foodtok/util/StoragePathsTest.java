package com.example.foodtok.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

/** Unit tests for {@link StoragePaths}. */
public class StoragePathsTest {

  private static final String BASE = "https://abc.supabase.co/storage/v1/";

  @Test
  public void publicUrlInBucket_returnsObjectPath() {
    assertEquals("user/post/0.jpg", StoragePaths.objectPathFromPublicUrl(
        BASE + "object/public/images/user/post/0.jpg", BASE, "images"));
  }

  @Test
  public void otherBucket_returnsNull() {
    assertNull(StoragePaths.objectPathFromPublicUrl(
        BASE + "object/public/videos/user/a.mp4", BASE, "images"));
  }

  @Test
  public void otherHost_returnsNull() {
    assertNull(StoragePaths.objectPathFromPublicUrl(
        "https://evil.example/storage/v1/object/public/images/user/post/0.jpg", BASE, "images"));
  }

  @Test
  public void parentDirectorySegment_returnsNull() {
    assertNull(StoragePaths.objectPathFromPublicUrl(
        BASE + "object/public/images/../videos/user/a.mp4", BASE, "images"));
  }

  @Test
  public void bucketRootOnly_returnsNull() {
    assertNull(StoragePaths.objectPathFromPublicUrl(
        BASE + "object/public/images/", BASE, "images"));
  }

  @Test
  public void nullUrl_returnsNull() {
    assertNull(StoragePaths.objectPathFromPublicUrl(null, BASE, "images"));
  }
}
