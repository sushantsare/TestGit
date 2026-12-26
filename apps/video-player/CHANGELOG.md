# Changelog

Play release notes come from here (≤ 500 characters per language). The app itself shows no "What's new" screen.

## 1.4.0 · 26 Dec 2026
- Previous and Next beside Play in the Clean layout. Held upright, the phone shows them on their own row above Lock, Zoom, Rotate and PiP.
- Everything is sorted by name from the start: A at the top, Z at the bottom, 1 before 2 before 10. Phones with the old "newest first" move over once.
- Sort button inside every folder, USB folders too. Each folder keeps its own sort, and videos play in that order.
- Zooming shows its percentage in the middle of the screen. The side bar that never went away is gone; pinching settles on exactly 100 % with a light tick.
- Pinching also works when the second finger lands later, and never skips the video by accident.
- "Repeat one" stays on when the backup engine takes over.
- Volume (above 100 %) and brightness (above 50 %) bars warm up smoothly to red.

## 1.3.0 · 26 Dec 2026
- Simpler home: no tabs. VidOne on the left, a search lens and Settings on the right, then Folders / All videos / Recent. Playlists and Courses are gone; Network moved into Settings.
- Folder and video cards follow Google's Material 3 Expressive list sizes and stand out more in dark and pure black. The count line shows the total size.
- Round floating play button in the colour of the selected pill: hides as you scroll down, comes back as you scroll up. Settings can switch it off.
- New player controls: plain icons without circles, play under a slim straight seek line that never grows, Tools and bookmark at the top right, lock at the bottom left. Status and navigation bars show with the controls.
- When a video ends, the next one plays; after the last one the player closes. No Replay page.
- USB drives: a plugged-in pen drive shows up on the home screen, plays directly and remembers where you stopped.
- Plays far more formats (WMV, RMVB, VOB, DivX, MPEG-2, WMA sound...): a second engine takes over by itself when needed.
- New black and white app icon. Kids lock removed. "Follow phone" is now "System".

## 1.2.1 · 24 Dec 2026
- Pull down to refresh now stays on screen while the library is checked, instead of springing back at once.

## 1.2.0 · 23 Dec 2026
- New look: Material 3 Expressive with Google Sans, calm green colours from the new emerald icon, and Material Symbols.
- Settings moved to a gear at the top right (last item of the side rail on tablets); the bottom bar is Library, Courses, Network, Playlists.
- The next video is always the one below it in the list. The play button resumes your last video (no extra Continue row).
- Up next card in the last 10 seconds with Cancel, frames while dragging the timeline, remembered audio and subtitle tracks per video.
- http links play, picture-in-picture slides in when you go Home, faster thumbnails, no repeated buttons in the player.

## 1.1.1 · 05 Dec 2026
- Back fades like every other page change (no more zoom); folders open with the same plain fade.
- Total count and size of your videos under the Library title, each folder's name and Courses.
- More space between the search box and the Folders / All videos / Recent buttons.

## 1.1.0 · 04 Dec 2026
- The app is now called VidOne (new app ID com.sushant.vidone: uninstall the old "Video Player" once).
- No more freeze when leaving a video or a folder with Back; freezes are now recorded in Diagnostics.
- Phone Back in the player asks "Press back again to exit"; the on-screen back arrow leaves at once.
- Opening a folder grows its name into the page title (Back shrinks it back); every other screen fades.
- Video pauses when it leaves the screen unless Background play is on.
- Private folder opens from Settings only; Library title row now sits above the search box.

## 1.0.0 · 04 Dec 2026 · first version
- Library with folders, all videos and recent; Continue watching card and a cookie "play last" button.
- Two player layouts: Clean + Tools (default) and MX style with play/pause in the bottom row.
- Bookmarks shown as dots on the seek bar; tap a dot to jump and see the note.
- Kids lock (tap the four corners clockwise to unlock), pause when headphones are unplugged, gentle fade-in.
- Respects .nomedia folders, "NEW" tag on unwatched videos, courses, playlists, links, SMB, Private folder.
- FFmpeg audio decoders for AC3 / E-AC3 / DTS.
