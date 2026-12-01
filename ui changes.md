# UI Changes Documentation — Soulmate Android App

This document outlines the UI enhancements and design refinements made to the Soulmate Android application to ensure a polished, WhatsApp-level user experience.

## Summary of UI Improvements

1. **Full-Screen Send Location Screen (`LocationShareScreen`)**
   - Replaced the previous popup dialog with a dedicated full-screen Send Location interface matching the user's reference design.
   - Features a top app bar with back navigation, title *"Send location"*, search, and refresh actions.
   - Includes a rich top map preview section with dark map styling, Google branding, expand/my-location controls, and a central map pin marker.
   - Bottom scrollable panel includes the *"Share live location"* option, *"Nearby places"* header, *"Send your current location"* card, and dynamic nearby place list items.

2. **Google Maps Android SDK Integration Guidelines (Real Map Tiles Setup)**
   - To render real live interactive map tiles (like WhatsApp) instead of simulated layouts, integrate the **Google Maps Android SDK**:
     - **Dependencies**: Add `play-services-maps` and `maps-compose` to `build.gradle.kts`.
     - **Manifest Configuration**: Register the Google Maps API key in `AndroidManifest.xml`:
       ```xml
       <meta-data
           android:name="com.google.android.geo.API_KEY"
           android:value="YOUR_GOOGLE_MAPS_API_KEY" />
       ```
     - **Compose Integration**: Use the `GoogleMap` composable or wrap `MapView` inside an `AndroidView` within `LocationShareScreen`.

3. **Keyboard & Soft Input Handling**
   - Configured `android:windowSoftInputMode="adjustResize"` on `MainActivity` in `AndroidManifest.xml` to ensure the activity window resizes correctly when the soft keyboard appears.
   - Fixed composer input bar positioning and prevented typebox hiding or displacement during keyboard typing.
   - Added proper `LazyColumn` bottom padding (`contentPadding`) and `imePadding()` to ensure message history scrolls smoothly and remains fully visible above the chat composer input bar and keyboard.

4. **Scoped Toasts & Success/Error Banners**
   - Removed global banner toasts from the chat list/home screen (`SoulmateHomeScreen`) so that success and error messages no longer leak across unrelated pages.
   - Scoped status banners and success messages (such as "Chat cleared") strictly to their originating views with auto-dismissal after 2 seconds.

5. **WhatsApp-Level Media & Location Message Redesign**
   - **Image & Video Bubbles (`StandardMediaBubbleContent`)**:
     - Upgraded image/video message cards with WhatsApp-standard corner rounding (`14.dp`), aspect ratio containment, centered play overlay and duration badge for videos.
     - Added dark translucent timestamp & read-receipt pills overlaid on the bottom-right corner of media bubbles, mirroring WhatsApp's exact visual layout.
   - **Location Message Bubbles (`LocationBubbleContent`)**:
     - Redesigned sent location messages into interactive WhatsApp-style map cards.
     - Features a map preview box with custom dark map styling, prominent location pin indicator, precise address/coordinates, and quick-action buttons.

6. **Enhanced Clear Chat Feature**
   - **Profile Name Checkbox**:
     - Added an interactive checkbox in the Clear Chat dialog labeled *"Also delete for <User's Profile Name>"* (using the actual chat partner's profile name from `chatRoom.title`, not username).
   - **Progress Loading Screen**:
     - When clearing chat, a dedicated loading overlay with *"clearing history"* text and a progress indicator is displayed.
   - **Auto-Disappearing Success Message**:
     - Upon successful clearance, a *"Chat cleared"* success banner appears for exactly 2 seconds before automatically dismissing.

7. **Action Button Loading States**
   - Added robust loading feedback and progress indicators across primary action buttons (Send, Location sharing, Clear Chat, etc.) to prevent duplicate taps and enhance responsiveness.

8. **Strict Adherence to Constraints**
   - All improvements are purely focused on UI/UX polish and client-side presentation without altering backend infrastructure.
