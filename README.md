# FoodTok

[![CI](https://github.com/clifftonowen/FoodTok/actions/workflows/ci.yml/badge.svg)](https://github.com/clifftonowen/FoodTok/actions/workflows/ci.yml)
[![Download APK](https://img.shields.io/badge/download-latest%20APK-3ddc84)](https://github.com/clifftonowen/FoodTok/releases/latest)
[![Platform](https://img.shields.io/badge/Android-7.0%2B%20(API%2024)-3ddc84)](#getting-started)
[![Language](https://img.shields.io/badge/Java-11-b07219)](#tech-stack)

> Swipe through recipe videos and photos, find dishes you can make with what you have,
> and ask Gemini about a recipe. FoodTok is an Android app written in Java.

**What you are looking at**

- Swipe up to the next recipe. Each post has a video or 1 to 10 swipeable photos.
  The feed uses nested `ViewPager2` pages and shares ExoPlayer instances between videos.
- Search with the ingredients you have. A custom trie (`data/Trie.java`) suggests
  names as you type. Each lookup takes O(L), where L is the length of what you typed.
- Ask Gemini 2.5 Flash about a recipe, or use it to check for allergens, generate cooking
  instructions, and estimate calories. Supabase Edge Functions call Gemini using a key
  stored as a Supabase secret.
- The For You feed uses a max-heap priority queue and a HashMap of your interests.
  Likes, saves, and not-interested actions affect how the app ranks recipes.

<!-- Add docs/demo.gif and put the four bullets beside it when the recording is ready.

<table>
<tr>
<td width="320" valign="top">

<img src="docs/demo.gif" width="300" alt="FoodTok demo: swiping the vertical recipe video feed, generating AI allergen and instruction insights, chatting with the per-recipe assistant, and searching by ingredient with Trie autocomplete">

</td>
<td valign="top">

...the four bullets go here...

</td>
</tr>
</table>
-->

<!-- Appetize browser demo. Uncomment after uploading the APK.
**[Try it in your browser](https://appetize.io/app/APPETIZE_PUBLIC_KEY)** &middot;
-->
**[Download the APK](https://github.com/clifftonowen/FoodTok/releases/latest)** &middot;
**[How it works](#architecture)** &middot;
**[Data structures](#data-structures--algorithms)** &middot;
**[Full feature list](#feature-set)**

<sub>Built for SUTD 50.001 Information Systems &amp; Programming, Spring 2026.</sub>

---

## Table of Contents

- [Overview](#overview)
- [Feature Set](#feature-set)
- [Architecture](#architecture)
- [Tech Stack](#tech-stack)
- [CI/CD & Releases](#cicd--releases)
- [Data Structures & Algorithms](#data-structures--algorithms)
- [OOP Design](#oop-design)
- [Project Structure](#project-structure)
- [Database Schema](#database-schema)
- [Getting Started](#getting-started)
- [Build & Test](#build--test)
- [Next Steps](#next-steps)
- [Team](#team)
- [License](#license)

---

## Overview

FoodTok stores ingredients with each recipe. The app uses them to match searches and
check recipes against your allergen list. Supabase handles sign-in, recipe data, and media
storage. Gemini handles recipe chat and AI insights.

We built the app for SUTD 50.001 and wrote our own data structures for SUTD 50.004.

---

## Feature Set

### Authentication & Onboarding

- Sign up or log in with an email and password through Supabase GoTrue. The app saves the
  session token (JWT) so you stay signed in.
- An OkHttp `Authenticator` tries to refresh the token when a request gets a 401 response.
- After signing up, choose an avatar, preferred cuisines, and allergens to avoid.
  The app uses these preferences to rank the feed.

### Feed & Discovery

- Swipe vertically between recipes. A nested ViewPager2 lets you swipe sideways between
  Ingredients, For You, and Chat.
- Videos play automatically. `FeedVideoPlayerPool` reuses ExoPlayer instances, and
  `VideoCache` caches video data.
- Switch to the grid to browse more recipes at once. The saved feed uses the
  `interactions` table to find recipes you've saved.
- Like, save, mark a recipe as not interested, or leave a comment. The app saves these
  actions to Postgres. Likes, saves, and not-interested actions affect recommendations.

### Recommendation Engine

- `RecipePriorityQueue` uses a max-heap to keep the highest-scoring recipe at the top.
  Inserting a recipe takes O(log n).
- A HashMap on `User` stores scores by tag. The changes are +30 for a preference, +5 for a
  like, +10 for a save, and -10 for not interested. Undo reverses the change.
- A recipe is left out of the feed if any of its tags scores below -10. Your allergen list
  does not change the ranking yet; the recipe page shows an allergen alert instead.
- The app uses the updated scores the next time it ranks the feed.

### Ingredient Search

- The custom trie (`data/Trie.java` and `data/TrieNode.java`) suggests ingredients from the
  catalog in O(L) time.
- Add several ingredients as chips in `SearchFragment`. Recipes with more matches appear first.
- You can also search for other users.

### Recipe Upload

- Record a video, pick one from your gallery, or choose 1 to 10 photos. Add ingredients,
  prep and cook times, and tags in the upload form.
- The app sends the media to Supabase Storage first. It then creates the recipe row
  through PostgREST in a separate request. Only one recipe upload runs at a time across the app.

### Photo Posts

- Photo posts arrived in v0.1.2 (Dec 2026). The phone saves each photo as a JPEG with a
  longest side of at most 1440 px. It strips EXIF data, including GPS location, before
  uploading to the public `images` Storage bucket.
- Photos sit in a nested ViewPager2 in the feed. At either end, swiping past the photos
  takes you to the Ingredients or Chat page.
- Database `CHECK` constraints require the exact photo link format the app writes and allow
  up to 10 links per post. The constraints also prevent mixing photos and video in one post.
- If a photo upload fails, the app asks Storage to delete the photos it already sent.

### Start Cooking

- Tap **Start Cooking** on the recipe page to see one instruction at a time. Tap **Next**
  to move on or **Finish** after the last step.

### Comments

- Open comments in a panel at the bottom of the screen. The list refreshes after you post.

### AI Features (Gemini 2.5 Flash)

- Each recipe has its own chat. The app keeps the full transcript on the phone and sends
  the most recent **6 messages** as context. The Edge Function caps input at 20 turns,
  2000 characters per message, and a 64 KB body.
- The Edge Functions build prompts from the recipe fields the app sends
  (`supabase/functions/_shared/prompts.ts`).
- **Generate AI Insights** returns allergens, cooking instructions, estimated calories,
  and suggested tags in one JSON response.
- The app caches those results by `recipeId` so it can reuse them without another request.
- The app shows a rate limit message when an AI request returns a 429 error.

### Profile & Social

- Change your avatar, username, preferences, and allergen list.
- Follow or unfollow people, view followers and following lists, and browse other users' recipe grids.
- Press and hold your own recipe on your profile grid to edit its ingredient list or
  delete it. Deleting a photo post also asks Storage to remove its files.

### UX Polish

- The dark theme uses colours from `values-night`. Layouts share colours from `colors.xml`.
- The offline preview uses mock services and blocks outgoing HTTP requests.
- Press and hold a grid tile. The tile grows, the phone vibrates, and the like, save,
  and not-interested buttons appear.
- A dark gradient keeps text readable over media. Feed controls stay clear of system bars.
- The bottom navigation stays on-screen when the keyboard opens.

---

## Architecture

```
┌──────────────────────────┐       Retrofit + OkHttp
│    Android (Java, XML)   │──────────┐
│  MVVM-lite: UI / Service │          │
│  / Model layers          │          ▼
└──────────────────────────┘   ┌──────────────────┐
            │                  │   Supabase       │
            │                  │  ┌────────────┐  │
            │                  │  │  GoTrue    │  │
            │                  │  │  (Auth)    │  │
            │                  │  └────────────┘  │
            │                  │  ┌────────────┐  │
            │                  │  │ PostgREST  │  │
            │                  │  │ (Postgres) │  │
            │                  │  └────────────┘  │
            │                  │  ┌────────────┐  │
            │                  │  │  Storage   │  │
            │                  │  │  (media)   │  │
            │                  │  └────────────┘  │      ┌────────────────┐
            │                  │  ┌────────────┐  │      │  Gemini REST   │
            │                  │  │ Edge Funcs │──┼─────►│  2.5 Flash     │
            │                  │  │ gemini-chat│  │      └────────────────┘
            │                  │  │ gemini-    │  │       key = Supabase
            │                  │  │   enrich   │  │       secret, never
            │                  │  └────────────┘  │       on the device
            │                  └──────────────────┘
            └─── ExoPlayer ◄─── HLS/MP4 (direct Storage URL)
```

Supabase handles sign-in, stores media, and exposes Postgres through PostgREST.
The `gemini-chat` and `gemini-enrich` Edge Functions call Gemini with a key stored as a
Supabase secret. The release workflow scans the compiled Android code (DEX) for the Gemini
endpoint and `AIza…` key patterns. It fails if it finds either.

### Service Architecture

Each service has an interface and two implementations. One talks to Supabase. The mock
uses sample data so the app can run offline.

```
IRecipeService ──► SupabaseRecipeService   (prod)
                └─ MockRecipeService       (tests / offline)

IChatService  ──► SupabaseChatService
                └─ MockChatService

IAuthService  ──► SupabaseAuthService
                └─ MockAuthService

...and so on for comments, interactions, enrichment.
```

A provider chooses the implementation based on whether credentials are available.
The rest of the app calls the same interface either way.

---

## Tech Stack

| Layer | Technology                                                   |
|---|--------------------------------------------------------------|
| Client | Android (Java), XML layouts, Material Components, ViewPager2 |
| Networking | Retrofit 2.11 + OkHttp 4.12 + Gson 2.11                      |
| Video | AndroidX Media3 ExoPlayer (pooled + cached)                  |
| Images | Glide 4.16, AndroidX ExifInterface (photo orientation)       |
| Auth | Supabase GoTrue (JWT)                                        |
| Database | Supabase Postgres + PostgREST + Row Level Security           |
| Storage | Supabase Storage                                             |
| AI | Google Gemini 2.5 Flash (REST)                               |
| Build | Gradle Kotlin DSL, Java 11, Min SDK 24 / Compile SDK 36      |
| Testing | JUnit 4, Espresso                                            |

---

## CI/CD & Releases

**[`ci.yml`](.github/workflows/ci.yml)** runs `assembleDebug testDebugUnitTest lint` on every
push and pull request with JDK 21 on `ubuntu-latest`. It uploads the APK and build reports.
The reports upload even if a check fails. `lint-baseline.xml` records existing lint issues
so the check flags new ones.

**[`release.yml`](.github/workflows/release.yml)** runs on `v*` tags. It builds the demo APK
using repository secrets and scans the compiled code for `AIza` keys and
`generativelanguage.googleapis.com`. If the scan passes, the workflow publishes the APK
with install instructions. Only runs on `refs/tags/` publish a release. A manual run can
build and scan the APK.

**[Download the latest APK](https://github.com/clifftonowen/FoodTok/releases/latest)** &middot;
Android 7.0+ (API 24) &middot; debug-signed &middot; browse as a guest or sign up with any email.

---

## Data Structures & Algorithms

SUTD 50.004 requires us to write our own data structures. We can use Java collections
inside them.

| Structure | Location | Purpose | Complexity |
|---|---|---|---|
| **Trie** | `data/Trie.java` | Suggests ingredients as you type. | O(L) per lookup |
| **Max-Heap Priority Queue** | `data/RecipePriorityQueue.java` | Puts the highest-scoring recipe first. | O(log n) insert, O(1) peek |
| **HashMap Interest Profile** | `User.interestProfile` | Stores a score for each tag and updates it after likes, saves, and not-interested actions. | O(1) get/put |
| **HashSet-backed Allergen Check** | `Recipe.findBlacklistedIngredients()` | Checks recipe ingredients against the user's allergen list. | O(1) per ingredient |

The project has 94 JUnit unit tests. The test classes include `TrieTest`,
`RecipePriorityQueueTest`, `RecommendationServiceTest`, `ChatContextWindowTest`,
`ImageSizingTest`, `StoragePathsTest`, and `RecipeImageUrlsTest`.

---

## OOP Design

- **Encapsulation.** Models keep fields private and expose read-only lists with
  `Collections.unmodifiableList()`. `Ingredient` and `ChatMessage` are immutable.
- **Tell, Don't Ask.** `Recipe.containsAllergen()` lets a recipe check its own ingredients
  against a set of allergens.
- **Strategy Pattern.** Service callers use an interface. A provider picks the Supabase or
  mock implementation.
- **Singleton / Factory.** The app shares `AuthManager` and `SessionManager` instances.
  `*ServiceProvider` factories supply the services.
- **Adapter Pattern.** RecyclerView adapters bind data to views such as chat bubbles, grid
  tiles, and feed cards.
- **Observer / Callback.** Services report results through callbacks such as `AuthCallback`
  and `ChatCallback`.
- **Separation of Concerns.** Fragments handle the screen, services handle app logic, and
  adapters bind data to views.

The project follows the Google Java Style Guide. It uses two-space indents, 100-character
lines, K&R brace placement, braces for control flow, and class-level Javadoc on public types.

---

## Project Structure

```
com.example.foodtok
├── FoodTokApplication.java          # App entry point; initializes providers
├── adapters/                        # RecyclerView + ViewPager2 adapters
├── auth/                            # IAuthService, Supabase + Mock impls, AuthManager
├── data/                            # Custom Trie, TrieNode, RecipePriorityQueue
├── models/                          # Domain models (Recipe, User, Ingredient, ...)
│   └── dto/                         # API request/response DTOs
├── services/                        # Service interfaces, Supabase + Mock impls, providers
│                                    # RecommendationService (feed ranking)
├── ui/                              # Activities + Fragments
└── util/                            # ApiClient, SessionManager, video pool/cache, PhotoCompressor, StoragePaths
```

- `supabase/migrations/` contains the database changes for photo posts from Dec 2026.
- `scripts/seed_media.py` loads approved demo posts. It rejects images that still contain
  EXIF, XMP, or IPTC metadata.

---

## Database Schema

Supabase Auth stores accounts in `auth.users`. The app stores the rest of each user's
profile in `profiles`.

| Table | Purpose |
|---|---|
| `profiles` | Stores usernames, avatars, `interest_profile` (JSONB), and `blacklisted_ingredients` (TEXT[]). |
| `recipes` | Stores titles, descriptions, a video URL or photo links in `image_urls`, tags, prep and cook times, and estimated calories. |
| `ingredients` | Lists ingredients with allergen flags and calorie density. |
| `recipe_ingredients` | Links recipes to ingredients and stores `quantity` and `is_optional`. |
| `interactions` | Stores like, save, not_interested, and view events. Each user, recipe, and action combination is unique. |
| `comments` | Stores comments on each recipe. |
| `cookbooks` / `cookbook_recipes` | Store users' recipe collections. |
| `follows` | Links followers to the users they follow. Foreign keys keep those links tied to existing accounts. |

Row-Level Security limits users to changing their own rows.

We set up the original schema in the Supabase dashboard. The files in `supabase/migrations/`
need that schema to be in place before they can run.

---

## Getting Started

### Prerequisites

- Android Studio Koala or later
- JDK 11+
- A Supabase project (the free tier works for setup)
- A Google AI Studio API key for Gemini. Store it as a Supabase secret. The settings in
  `local.properties` connect the app to Supabase. See [AI proxy](#ai-proxy).

### Configuration

Create `local.properties` in the project root. The repository ignores this file.

```properties
SUPABASE_URL=https://<your-project-ref>.supabase.co
SUPABASE_ANON_KEY=<your-supabase-anon-key>
```

At build time, `app/build.gradle.kts` adds these values to `BuildConfig`.
The app reads them through `util/Constants.java`.

<a name="ai-proxy"></a>
### AI proxy

The app sends its AI requests to the Edge Functions in `supabase/functions/`.
The functions read the API key from a Supabase secret.

| Function | Used by |
|---|---|
| `gemini-chat` | Per-recipe cooking assistant |
| `gemini-enrich` | Allergen detection, instruction generation, calorie estimate |

Link your project, set the key, and deploy both functions.

```bash
supabase link --project-ref <your-project-ref>
supabase secrets set GEMINI_API_KEY=<your-key>
supabase functions deploy gemini-chat gemini-enrich
```

`Constants.isAiProxyConfigured()` checks for `SUPABASE_URL` and `SUPABASE_ANON_KEY`.
If either is missing, the app uses mock services.

## Build & Test

### Offline UI preview

Builds use live services when you set the credentials. For an offline preview, use this
build flag. It selects mock services and blocks outgoing requests in OkHttp.

```bash
./gradlew assembleDebug -Pfoodtok.stub=true
```

The preview runs without Supabase credentials.

```bash
./gradlew assembleDebug         # Build debug APK
./gradlew assembleRelease       # Build release APK
./gradlew lint                  # Lint checks
./gradlew test                  # 94 local JVM unit tests
./gradlew connectedAndroidTest  # Instrumented tests (device/emulator required)
```

---

## Next Steps

### 1. Move Gemini behind a Supabase Edge Function (done)

Both AI features now call Gemini through Supabase. See [AI proxy](#ai-proxy).

### 2. Upgrade Gemini API to a paid tier

The free tier allows 15 RPM / 1,500 RPD (requests per minute and per day). Move to a paid
tier so more people can use chat and AI insights.

### 3. Press-and-hold video preview

Pressing and holding a grid tile already makes it grow and gives haptic feedback. Add a
press-and-hold video preview to feed cards. Use `Vibrator.vibrate(VibrationEffect)`
for feedback and `ScaleAnimation` or `View.animate().scaleX/Y()` with `MotionEvent`
to scale the preview.

### 4. Landing page and browser demo

Host the APK in a browser-based Android emulator so people can try it without installing
it. Add a Vercel page with links to the demo and the GitHub release.

### Other work before launch

- Load more recipes as you scroll. The feed currently fetches the newest 20 recipes in
  one PostgREST `Range` request and ranks them on the phone.
- Make uploads safe to retry. [Issue #4](https://github.com/clifftonowen/FoodTok/issues/4)
- Add a baseline migration that creates the original database schema.
  [Issue #5](https://github.com/clifftonowen/FoodTok/issues/5)
- Use Room to keep recent feed items and saved recipes available offline.
- Add Crashlytics and usage tracking (Firebase or PostHog).
- Prepare Play Store screenshots, listing text, a privacy policy, and the data safety form.
- Add Espresso smoke tests for signing in, opening the feed, liking, commenting, and saving.

---

## Team

**Group 31 (SUTD 50.001, Spring 2026)**

| Student ID | Name |
|---|---|
| 1009156 | Cliffton Owen Gunawan |
| 1009209 | Jeremy Leonard Purnomo |
| 1009180 | Brian Wong Wei Xiang |
| 1009147 | Giorgio Remiel Pohar |
| 1009185 | Vincent Alexander Yauvira |
| 1009143 | Jovyan |

---

## License

This project is submitted as academic coursework for SUTD 50.001 Information Systems & Programming.
Third-party libraries retain their original licenses. Supabase and Google Gemini are used under
their respective terms of service.
