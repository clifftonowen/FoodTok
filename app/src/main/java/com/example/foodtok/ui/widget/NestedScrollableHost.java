package com.example.foodtok.ui.widget;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewParent;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.viewpager2.widget.ViewPager2;

/**
 * Wraps a scrollable child (here, the photo carousel) that sits inside another ViewPager2 swiping
 * the same way.
 *
 * <p>Without this, the outer Ingredients / Feed / Chat pager and the inner photo pager fight over
 * every sideways swipe. This host lets the child keep the gesture while it can still scroll in
 * that direction. Once the child is at its first or last page, the swipe falls through to the
 * outer pager. Java port of the {@code NestedScrollableHost} sample from the AndroidX ViewPager2
 * samples.
 */
public class NestedScrollableHost extends FrameLayout {

  private final int touchSlop;
  private float initialX;
  private float initialY;

  /**
   * Creates the host from code.
   *
   * @param context view context
   */
  public NestedScrollableHost(@NonNull Context context) {
    this(context, null);
  }

  /**
   * Creates the host from XML.
   *
   * @param context view context
   * @param attrs XML attributes
   */
  public NestedScrollableHost(@NonNull Context context, @Nullable AttributeSet attrs) {
    super(context, attrs);
    touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
  }

  @Override
  public boolean onInterceptTouchEvent(MotionEvent e) {
    handleInterceptTouchEvent(e);
    return super.onInterceptTouchEvent(e);
  }

  @Nullable
  private ViewPager2 findParentViewPager() {
    ViewParent parent = getParent();
    while (parent instanceof View && !(parent instanceof ViewPager2)) {
      parent = parent.getParent();
    }
    return parent instanceof ViewPager2 ? (ViewPager2) parent : null;
  }

  private boolean canChildScroll(int orientation, float delta) {
    if (getChildCount() == 0) {
      return false;
    }
    View child = getChildAt(0);
    int direction = delta > 0 ? -1 : 1;
    if (orientation == ViewPager2.ORIENTATION_HORIZONTAL) {
      return child.canScrollHorizontally(direction);
    }
    return child.canScrollVertically(direction);
  }

  private void handleInterceptTouchEvent(MotionEvent e) {
    ViewPager2 parentPager = findParentViewPager();
    if (parentPager == null || getParent() == null) {
      return;
    }
    int orientation = parentPager.getOrientation();
    // A single-photo carousel cannot scroll at all, so leave every gesture to the parents.
    if (!canChildScroll(orientation, -1f) && !canChildScroll(orientation, 1f)) {
      return;
    }

    if (e.getAction() == MotionEvent.ACTION_DOWN) {
      initialX = e.getX();
      initialY = e.getY();
      getParent().requestDisallowInterceptTouchEvent(true);
    } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
      float dx = e.getX() - initialX;
      float dy = e.getY() - initialY;
      boolean isPagerHorizontal = orientation == ViewPager2.ORIENTATION_HORIZONTAL;
      // Halve the movement along the pager's axis so diagonal drags favour the other axis.
      float scaledDx = Math.abs(dx) * (isPagerHorizontal ? 0.5f : 1f);
      float scaledDy = Math.abs(dy) * (isPagerHorizontal ? 1f : 0.5f);

      if (scaledDx > touchSlop || scaledDy > touchSlop) {
        if (isPagerHorizontal == (scaledDy > scaledDx)) {
          // Gesture is across the pager's axis (e.g. vertical feed scroll): let parents take it.
          getParent().requestDisallowInterceptTouchEvent(false);
        } else {
          boolean childCanScroll = canChildScroll(orientation, isPagerHorizontal ? dx : dy);
          getParent().requestDisallowInterceptTouchEvent(childCanScroll);
        }
      }
    }
  }
}
