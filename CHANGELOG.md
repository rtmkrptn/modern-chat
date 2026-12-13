# Changelog

## 1.1.0 (2026-12-13)

- **The input bar is yours to arrange.** Buttons that do not fit, or that you take out, wait in a
  shade behind "⋯". Press Edit there (or right-click a button) to drag buttons in and out and
  put them in any order. Make your own buttons: a short name, an icon (a letter, or an emoji from
  the picker), and a command (with the same help as in chat) or text that is sent at once or
  typed into the box to finish.
- **Shortcuts for every button**, in open chat (Ctrl/Cmd or Alt with a key) and in the game
  (set in Controls, like any key). A shortcut the text box needs, or one another button has, is
  refused with the reason, and a key that ran a shortcut never also types or reaches the game.
  The clipboard history is Ctrl/Cmd+Shift+V by default, as before.
- **A GIF or picture sent on its own is just the picture.** In Messenger it no longer sits in a
  bubble: its corners are rounded, the time is on it and the sender's head beside it. In every
  style pictures round off like the style's surfaces, and a GIF has a small GIF label in its corner.
- **Loading pictures and GIFs hold their own place.** The place kept for them while they load has
  the size they will have (a picture's size is read from its first bytes) and their shape, so
  nothing jumps or changes shape when they arrive.
- **Fixed:** the game could crash when a GIF or picture dropped from memory came back on screen
  and loaded again while the chat was drawing.
- For other mods:
  - `ChatActions` adds a button to the input bar, with an icon, a state and a key.
  - Media can say its shape (round) and what to show over it (how far it has played, whether it
    has sound); the chat style draws these in its own look, in chat and under the closed chat.
  - Media can be shown bare, with no bubble or card behind it (a round video), and can say its
    size before it loads (`Source.size`), so its place is kept in its shape.
  - Media can ask to stay on screen (`keepOnScreen`): Modern Chat then moves it between the chat
    and a place under the closed chat, in one continuous movement, never drawn twice or missing.
    A widget under the closed chat can stay in the column where open chat showed its media.

## 1.0.1 (2026-12-13)

- **Fixed:** turning Colour emoji off did not make emoji black and white. Single emoji stayed in
  colour, because the game font draws them in colour for signs and books. Now chat, the input
  box and link cards draw them in the game font's black-and-white symbols, and the switch
  applies to messages already in chat too. Signs and books keep colour emoji.
- **Fixed:** a system message with an arrow in it, such as "Open Settings → Sound", was taken for a
  player's message: its start was cut off and shown as a player's name. A sender is now guessed
  before an arrow only when what stands before it looks like ranks and a name.
- For other mods: an API to show their own media in chat and to keep space free under the
  closed chat (`dev.rtmkrptn.modernchat.api`).

## 1.0.0 (2026-12-12)

First release. Client-side only, for Minecraft 26.1, 26.2, 26.3 and 26.4 (one file per version;
patch releases such as 26.1.2 use their version's file) with Fabric Loader 0.20.1+ and Fabric API;
works on any server.

- **Pictures and GIFs in chat:** links to pictures from any HTTPS site show in place of the
  link; click one to open it. Web page links get a preview card (site, title, description,
  picture), always, on hover or never. Private, local and loopback
  addresses are refused. Choose how they show: in chat, as a preview popup on hover (styled
  for Classic, Modern and Messenger), or as plain links; switching re-shows messages already
  in chat. YouTube links show the video's thumbnail; pages are read only up to the end of
  their head (so big pages like YouTube's still get a preview).
- **Chat styles:** *Modern* (pixel-art cards with heads, coloured names and times; yours in
  blue), *Messenger* (Telegram-style pixel-art bubbles, yours on the right) or *Classic* (vanilla).
  Full-height chat while it is open, smooth pixel scrolling, message grouping within a set time.
- **Themes:** each style (Modern, Messenger, Classic) has its own editable theme: colours
  (messages, yours, service pills, accent, dividers, time), background and text opacity, text
  size, width, open and closed height, padding, gaps, corner roundness, animation speed and
  bounce. Edit it on the new *Appearance* screen (Settings → Chat, or vanilla's Chat Settings);
  in a world the chat beside it is a live preview. Saved in `config/modernchat/themes/<style>.json`,
  one file per style; *Reset to default* puts a style back as it ships.
- The chat no longer reads vanilla's Chat Settings for its look: text size, width, heights,
  line spacing and opacities come from the theme, and vanilla's Chat Settings no longer offer
  them (a button to *Appearance* is there instead). A 0% background in vanilla no longer
  strips the cards and bubbles. options.txt is left as it was.
- **Message lifetime is the mod's own:** how long a message stays in the closed chat is decided
  by Modern Chat (10 s, as vanilla, after the message or its group's newest message), not by
  vanilla's fade. A message that times out plays its style's exit animation; one pushed out of
  *Always show last* goes the same way.
- **Fading:** cards fade out as a whole, or message by message; optionally keep the last
  1–20 messages on screen.
- **Picture quality:** Low, Normal, High or Best, up to your screen's resolution.
- **Emoji:** `:shortcode:` emoji (type `:` and a few letters; ↑/↓ and click, or Enter to send with the highlighted one), a picker with search, categories and recents, and colour
  emoji (Twemoji) in chat and in the text box; switching colour emoji off or on changes every
  message at once.
- **GIF search:** trending and search through GIPHY, with your own free API key; the GIF tab shows "Powered by GIPHY", as GIPHY's API terms ask.
- **Translated** into English, Russian, Ukrainian, German, French, Spanish, Portuguese (Brazil),
  Italian, Chinese (Simplified) and Japanese, following the game's language; shared
  coordinates are written in the player's language too.
- **Select and copy chat text:** drag to select (blue highlight), double-click for a word, Ctrl/Cmd+C.
- **Clipboard history:** a popup above the chat toolbar with everything you copied in game; click
  to paste, × to remove, search. Text-only, optionally saved between sessions; press `J`.
- **Anti-spam:** a message someone repeats more than N times (each within a minute) is hidden on your client. Settings → Chat → *Anti-spam* (off, 1, 2, 3, 5, 10; default 3). Your own messages are never hidden.
- **Links without https://:** `site.com/page`, `www.site.com` and the like become links too (loaded over HTTPS).
- **Link previews:** on hover by default; in *Always* mode the card takes the link's place, like pictures.
- **Changing the chat look** rebuilds messages already in chat.
- **Emoji sequences in the text box** (👨‍🦲, flags, skin tones) are one glyph: the cursor steps over them and Backspace deletes them whole.
- **Keep system messages / Keep links & media:** with *Always show last* on, choose whether server and game messages, and messages with links, pictures or GIFs, stay too; the others fade as usual. A message pushed out of the kept ones fades out over a second; the place of any faded message closes smoothly, and opens again smoothly when chat opens. Backgrounds and bubbles move and fade together with their text; a message that was on screen when chat closes fades out instead of vanishing. A message coming back or going away keeps its own place and is uncovered or covered by the messages above it, never drawn over its neighbours; new messages open their place the same way, so older ones glide up instead of jumping. Messages that open chat shows but the smaller closed chat cannot fit fade out as chat closes and back in as it opens, instead of vanishing. Scrolled up, the view no longer jumps when a picture loads or the chat is rebuilt. The mod is now called Modern Chat (the mod id stays `modernchat`, so settings carry over). Messenger service pills are centred across the whole chat area.
- **Server chat formats:** on servers whose chat plugins send ready-made lines, the player is now recognised (by the tab list, the name's click or hover, or its place in the line), so their messages get a head, a coloured name and group into one card like vanilla chat.
- **Anti-junk** (Settings → Chat): in those formats, shows only the player's name, without the extras around it; switching it changes messages already in chat. The *Emoji* settings moved to the *Pictures & GIFs* tab to make room.
- **Each style animates its own way:** Modern keeps its snappy motion. Messenger: a new bubble flies in from its sender's side (yours from the right, everyone else's from the left) on a slightly bouncy spring; service pills pop up from a little smaller; a bubble timing out of the closed chat drifts back toward its side as it fades. Classic: calm springs, a new line rising a few pixels into place. Animations can now run on springs (smooth start and stop, no jerk when the target changes); the open-chat slide moves by fractions of a pixel instead of whole GUI pixels.
- **Always show last: last group:** a new choice that keeps the newest card (or run of bubbles) whole, however many messages it has.
- **Top message no longer flickers:** opening chat, the oldest message's top edge no longer appears a couple of pixels late; it fades in whole.
- **Design system:** Classic, Modern and Messenger are now separate design systems, each with its own tokens (sizes, colours, speeds), its own drawing and its own animations, built from shared master components (card, bubble, dividers, head, time, panels). Nothing outside a system checks which style is on. See `docs/DESIGN-SYSTEM.md`. Looks are unchanged.
- **Top message opens smoothly:** when chat opens over a fresh message, the topmost card's edge now grows in with it instead of appearing a moment later.
- **Grouping follows the setting:** changing *Group messages within* regroups messages already in chat (before, only new messages followed it), so turning it off splits every run and each bubble gets its time back.
- **Chat laid out by message:** chat is now worked out once a frame per message, and drawing, hovering and clicking all use that one layout; each message animates its own place and fade. Each message's card or bubble is drawn in one piece, and pictures, GIFs and link cards are drawn whole instead of in line-high strips, so a fading picture no longer shows darker seams; a picture can be clicked only where it shows. Messages closing, opening, being kept or no longer fitting the closed chat all move the same way, so the jumps and teleports of the old per-line corrections are gone. `"newRenderer": false` in the config goes back to the old way.
- **Coordinate sharing:** one click inserts your position; respects `reducedDebugInfo`.
- **Settings** in three tabs: Chat, Pictures & GIFs, Clipboard.
- **For anyone who tried the pre-release builds:** the mod's id is now `modernchat` (it was
  `chatkit`). Settings, themes, clipboard history and key bindings from `config/chatkit*` move over
  by themselves on the first launch. The client command is now `/modernchat`.
