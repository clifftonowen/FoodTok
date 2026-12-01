package com.example.foodtok.ui;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

/**
 * Tracks the one recipe upload that may run at a time, for {@link UploadRecipeFragment}.
 *
 * <p>It is a process-wide singleton because an upload keeps running after the user leaves the
 * form, and even after they close the app's screen and reopen it while the process lives. Any
 * form opened meanwhile sees the running upload and keeps Post disabled. Without this, a second
 * form could start a duplicate post.
 */
public final class UploadTracker {

  /** Where an upload is. */
  public enum Phase {
    /** Nothing sent yet, or a finished upload was already shown. */
    IDLE,
    /** Upload running; Post must stay disabled. */
    UPLOADING,
    /** Recipe created. */
    DONE,
    /** Upload failed; {@link Status#message} says why. */
    FAILED
  }

  /** Immutable snapshot of the upload state. */
  public static final class Status {
    /** Current phase. */
    public final Phase phase;
    /** Recipe title on success, error text on failure, otherwise null. */
    public final String message;
    /** Id of the form that started the upload, or null when idle. */
    public final String ownerId;

    Status(Phase phase, String message, String ownerId) {
      this.phase = phase;
      this.message = message;
      this.ownerId = ownerId;
    }
  }

  private static final UploadTracker INSTANCE = new UploadTracker();

  private final MutableLiveData<Status> status =
      new MutableLiveData<>(new Status(Phase.IDLE, null, null));
  private volatile String ownerId;

  private UploadTracker() {
  }

  /**
   * Returns the tracker shared by every upload form in this process.
   *
   * @return the single tracker
   */
  public static UploadTracker getInstance() {
    return INSTANCE;
  }

  /**
   * Returns the upload state to observe.
   *
   * @return live upload state
   */
  public LiveData<Status> getStatus() {
    return status;
  }

  /**
   * Marks an upload as started, unless one is already running. Main thread only.
   *
   * @param formId id of the form starting the upload, so only that form closes when it is done
   * @return true if the caller may start the upload
   */
  public boolean tryStart(String formId) {
    Status current = status.getValue();
    if (current != null && current.phase == Phase.UPLOADING) {
      return false;
    }
    ownerId = formId;
    status.setValue(new Status(Phase.UPLOADING, null, formId));
    return true;
  }

  /**
   * Returns whether a form is on screen or waiting to show the result. Main thread only.
   *
   * @return true if some form is observing the upload state
   */
  public boolean hasForm() {
    return status.hasObservers();
  }

  /**
   * Records success. Safe to call from any thread.
   *
   * @param title the posted recipe's title
   */
  public void succeed(String title) {
    status.postValue(new Status(Phase.DONE, title, ownerId));
  }

  /**
   * Records failure. Safe to call from any thread.
   *
   * @param message why the upload failed
   */
  public void fail(String message) {
    status.postValue(new Status(Phase.FAILED, message, ownerId));
  }

  /** Clears a finished state once it has been shown, so it is not shown twice. Main thread only. */
  public void acknowledge() {
    ownerId = null;
    status.setValue(new Status(Phase.IDLE, null, null));
  }
}
