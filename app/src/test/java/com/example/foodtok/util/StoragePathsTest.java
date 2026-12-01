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
  public void percentEncodedKey_isDecoded() {
    assertEquals("user/post/my photo é.jpg", StoragePaths.objectPathFromPublicUrl(
        BASE + "object/public/images/user/post/my%20photo%20%C3%A9.jpg", BASE, "images"));
  }

  @Test
  public void encodedParentDirectory_returnsNull() {
    assertNull(StoragePaths.objectPathFromPublicUrl(
        BASE + "object/public/images/%2E%2E/videos/a.mp4", BASE, "images"));
  }

  @Test
  public void malformedEscape_returnsNull() {
    assertNull(StoragePaths.objectPathFromPublicUrl(
        BASE + "object/public/images/user/post/bad%zz.jpg", BASE, "images"));
  }

  @Test
  public void queryString_isNotPartOfKey() {
    assertEquals("user/post/0.jpg", StoragePaths.objectPathFromPublicUrl(
        BASE + "object/public/images/user/post/0.jpg?width=200", BASE, "images"));
  }

  @Test
  public void dotsInsideFileName_areKept() {
    assertEquals("user/post/a..b.jpg", StoragePaths.objectPathFromPublicUrl(
        BASE + "object/public/images/user/post/a%2E%2Eb.jpg", BASE, "images"));
  }

  @Test
  public void currentDirectorySegment_returnsNull() {
    assertNull(StoragePaths.objectPathFromPublicUrl(
        BASE + "object/public/images/user/%2E/0.jpg", BASE, "images"));
  }

  @Test
  public void emptySegment_returnsNull() {
    assertNull(StoragePaths.objectPathFromPublicUrl(
        BASE + "object/public/images/user//0.jpg", BASE, "images"));
  }

  @Test
  public void nullUrl_returnsNull() {
    assertNull(StoragePaths.objectPathFromPublicUrl(null, BASE, "images"));
  }
}
