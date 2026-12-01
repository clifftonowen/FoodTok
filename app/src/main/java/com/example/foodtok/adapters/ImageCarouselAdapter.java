package com.example.foodtok.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.foodtok.R;

import java.util.ArrayList;
import java.util.List;

/**
 * Shows the photos of a photo-carousel recipe post, one full-screen slide per photo.
 *
 * <p>Photos are fitted, not cropped, so tall and wide shots both show the whole dish.
 */
public class ImageCarouselAdapter extends RecyclerView.Adapter<ImageCarouselAdapter.SlideHolder> {

  private final List<String> imageUrls;

  /**
   * Creates the adapter.
   *
   * @param imageUrls photo URLs in display order; copied so later changes to the list are ignored
   */
  public ImageCarouselAdapter(@NonNull List<String> imageUrls) {
    this.imageUrls = new ArrayList<>(imageUrls);
  }

  @NonNull
  @Override
  public SlideHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
    View view = LayoutInflater.from(parent.getContext())
        .inflate(R.layout.item_carousel_image, parent, false);
    return new SlideHolder(view);
  }

  @Override
  public void onBindViewHolder(@NonNull SlideHolder holder, int position) {
    Glide.with(holder.image)
        .load(imageUrls.get(position))
        .fitCenter()
        .into(holder.image);
    holder.image.setContentDescription(holder.image.getContext().getString(
        R.string.carousel_photo_description, position + 1, imageUrls.size()));
  }

  @Override
  public void onViewRecycled(@NonNull SlideHolder holder) {
    Glide.with(holder.image).clear(holder.image);
    super.onViewRecycled(holder);
  }

  @Override
  public int getItemCount() {
    return imageUrls.size();
  }

  /** Holds the single ImageView of one carousel slide. */
  static class SlideHolder extends RecyclerView.ViewHolder {
    final ImageView image;

    SlideHolder(@NonNull View itemView) {
      super(itemView);
      image = itemView.findViewById(R.id.carouselImage);
    }
  }
}
