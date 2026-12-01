package com.example.foodtok.models;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.foodtok.models.dto.RecipeDto;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

/** Tests for photo-carousel support on {@link Recipe} and its DTO mapping. */
public class RecipeImageUrlsTest {

  private Recipe newRecipe() {
    return new Recipe("r1", "Toast", "", new ArrayList<>(), new ArrayList<>());
  }

  @Test
  public void newRecipe_hasNoImages_isNotPhotoPost() {
    Recipe recipe = newRecipe();
    assertTrue(recipe.getImageUrls().isEmpty());
    assertFalse(recipe.isPhotoPost());
  }

  @Test
  public void setImageUrls_keepsOrder_andMarksPhotoPost() {
    Recipe recipe = newRecipe();
    recipe.setImageUrls(Arrays.asList("a.jpg", "b.jpg", "c.jpg"));
    assertTrue(recipe.isPhotoPost());
    assertEquals(Arrays.asList("a.jpg", "b.jpg", "c.jpg"), recipe.getImageUrls());
  }

  @Test
  public void setImageUrls_dropsNullAndBlankEntries() {
    Recipe recipe = newRecipe();
    recipe.setImageUrls(Arrays.asList(" a.jpg ", null, "", "  "));
    assertEquals(Arrays.asList("a.jpg"), recipe.getImageUrls());
  }

  @Test
  public void setImageUrls_null_clearsImages() {
    Recipe recipe = newRecipe();
    recipe.setImageUrls(Arrays.asList("a.jpg"));
    recipe.setImageUrls(null);
    assertFalse(recipe.isPhotoPost());
  }

  @Test
  public void setImageUrls_copiesInput() {
    Recipe recipe = newRecipe();
    List<String> source = new ArrayList<>(Arrays.asList("a.jpg"));
    recipe.setImageUrls(source);
    source.add("b.jpg");
    assertEquals(1, recipe.getImageUrls().size());
  }

  @Test(expected = UnsupportedOperationException.class)
  public void getImageUrls_isReadOnly() {
    Recipe recipe = newRecipe();
    recipe.setImageUrls(Arrays.asList("a.jpg"));
    recipe.getImageUrls().add("b.jpg");
  }

  @Test
  public void getCoverImageUrl_prefersThumbnail() {
    Recipe recipe = newRecipe();
    recipe.setThumbnailUrl("thumb.jpg");
    recipe.setImageUrls(Arrays.asList("a.jpg"));
    assertEquals("thumb.jpg", recipe.getCoverImageUrl());
  }

  @Test
  public void getCoverImageUrl_fallsBackToFirstPhoto() {
    Recipe recipe = newRecipe();
    recipe.setThumbnailUrl("  ");
    recipe.setImageUrls(Arrays.asList("a.jpg", "b.jpg"));
    assertEquals("a.jpg", recipe.getCoverImageUrl());
  }

  @Test
  public void getCoverImageUrl_nullWhenNothingAvailable() {
    assertNull(newRecipe().getCoverImageUrl());
  }

  @Test
  public void toDomain_nullImageUrls_mapsToVideoPost() {
    RecipeDto dto = new RecipeDto();
    dto.id = "r1";
    dto.title = "Soup";
    dto.videoUrl = "v.mp4";
    dto.imageUrls = null;
    Recipe recipe = dto.toDomain();
    assertFalse(recipe.isPhotoPost());
    assertEquals("v.mp4", recipe.getVideoUrl());
  }

  @Test
  public void toDomain_emptyImageUrls_mapsToVideoPost() {
    RecipeDto dto = new RecipeDto();
    dto.id = "r1";
    dto.imageUrls = new String[0];
    assertFalse(dto.toDomain().isPhotoPost());
  }

  @Test
  public void toDomain_imageUrls_mapsInOrder() {
    RecipeDto dto = new RecipeDto();
    dto.id = "r1";
    dto.imageUrls = new String[] {"1.jpg", "2.jpg"};
    Recipe recipe = dto.toDomain();
    assertTrue(recipe.isPhotoPost());
    assertEquals(Arrays.asList("1.jpg", "2.jpg"), recipe.getImageUrls());
  }

  @Test
  public void dtoCover_prefersThumbnail() {
    RecipeDto dto = new RecipeDto();
    dto.thumbnailUrl = "thumb.jpg";
    dto.imageUrls = new String[] {"a.jpg"};
    assertEquals("thumb.jpg", dto.coverImageUrl());
  }

  @Test
  public void dtoCover_fallsBackToFirstPhoto() {
    RecipeDto dto = new RecipeDto();
    dto.imageUrls = new String[] {" ", "a.jpg", "b.jpg"};
    assertEquals("a.jpg", dto.coverImageUrl());
  }

  @Test
  public void dtoCover_isNullForVideoWithoutThumbnail() {
    RecipeDto dto = new RecipeDto();
    dto.videoUrl = "v.mp4";
    assertNull(dto.coverImageUrl());
  }
}
