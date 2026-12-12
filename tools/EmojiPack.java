import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Builds Modern Chat's colour emoji resources from Twemoji's 72x72 PNGs and Unicode's emoji-test.txt.
 * Run with a JDK:
 *
 *   java tools/EmojiPack.java <twemoji>/assets/72x72 emoji-test.txt src/main/resources
 *
 * Writes:
 *   assets/modernchat/textures/font/emoji.png   one sheet, 64 cells of 32x32 per row
 *   assets/modernchat/font/emoji.json           a bitmap font: emoji n is code point U+F0000 + n
 *   assets/modernchat/emoji_data.tsv            n, sequence (hex), group, picker-visible, name
 *   assets/modernchat/textures/font/emoji_plain.png + assets/minecraft/font/default.json
 *                                            single-character emoji (no variation selector needed)
 *                                            added to the game's own font, so they show in colour
 *                                            everywhere text is drawn, the chat box included
 *   assets/modernchat/textures/emoji_hd/n.png  the 72px original, for the picker (visible ones)
 */
public class EmojiPack {
    static final int CELL = 32;
    static final int COLS = 64;
    static final int PUA = 0xF0000;

    record Entry(String hex, String group, boolean visible, String name, Path file) {}

    static final java.util.Set<String> SAFE_GROUPS = java.util.Set.of("Smileys & Emotion", "People & Body",
            "Animals & Nature", "Food & Drink", "Travel & Places", "Objects");

    public static void main(String[] args) throws IOException {
        Path pngs = Path.of(args[0]);
        List<String> lines = Files.readAllLines(Path.of(args[1]), StandardCharsets.UTF_8);
        Path out = Path.of(args[2]);

        List<Entry> entries = new ArrayList<>();
        String group = "";
        for (String line : lines) {
            if (line.startsWith("# group:")) {
                group = line.substring(8).trim();
                continue;
            }
            if (line.isBlank() || line.startsWith("#")) continue;
            String[] semi = line.split(";", 2);
            String status = semi[1].split("#", 2)[0].trim();
            if (!status.equals("fully-qualified")) continue;
            String[] cps = semi[0].trim().toLowerCase(Locale.ROOT).split("\\s+");
            String comment = semi[1].split("#", 2)[1].trim();
            // "😀 E1.0 grinning face": drop the emoji and the version.
            String[] parts = comment.split(" ", 3);
            String name = parts.length == 3 ? parts[2] : comment;

            String full = String.join("-", cps);
            boolean zwj = full.contains("200d");
            String twName = zwj ? full : full.replace("-fe0f", "").replace("fe0f-", "");
            Path file = pngs.resolve(twName + ".png");
            if (!Files.exists(file)) file = pngs.resolve(full.replace("-fe0f", "") + ".png");
            if (!Files.exists(file)) file = pngs.resolve(full + ".png");
            if (!Files.exists(file)) continue;

            boolean skinTone = full.matches(".*\\b1f3f[b-f]\\b.*");
            boolean visible = !skinTone && !group.equals("Component");
            entries.add(new Entry(full, group, visible, name, file));
        }

        // Full-size copies for the picker.
        Path hd = out.resolve("assets/modernchat/textures/emoji_hd");
        Files.createDirectories(hd);
        try (var old = Files.list(hd)) {
            for (Path f : old.toList()) Files.delete(f);
        }
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).visible()) Files.copy(entries.get(i).file(), hd.resolve(i + ".png"));
        }

        // Single code points with emoji presentation (no FE0F in the fully-qualified form): safe
        // to put in the default font. Text-style ones like (c) or arrows stay as the game draws them.
        List<Entry> plain = new ArrayList<>();
        for (Entry e : entries) {
            if (!e.hex().contains("-")) plain.add(e);
            // Emoji written as one character plus U+FE0F (the "as emoji" marker), like ✌️ ❤️ ☺️:
            // the bare character goes in too, from the groups where it is meant as a picture.
            // Symbols (© ™ arrows ✔), card suits and the like stay as the game draws them.
            else if (e.hex().matches("[0-9a-f]+-fe0f") && SAFE_GROUPS.contains(e.group())) {
                plain.add(new Entry(e.hex().substring(0, e.hex().indexOf('-')), e.group(), e.visible(), e.name(), e.file()));
            }
        }
        writeSheet(plain, out.resolve("assets/modernchat/textures/font/emoji_plain.png"),
                out.resolve("assets/minecraft/font/default.json"), "modernchat:font/emoji_plain.png", false);
        System.out.println(plain.size() + " single-character emoji in the default font");

        int rows = (entries.size() + COLS - 1) / COLS;
        BufferedImage sheet = new BufferedImage(COLS * CELL, rows * CELL, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = sheet.createGraphics();
        StringBuilder tsv = new StringBuilder();
        List<String> charRows = new ArrayList<>();
        StringBuilder row = new StringBuilder();
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            BufferedImage src = ImageIO.read(e.file().toFile());
            Image small = src.getScaledInstance(CELL, CELL, Image.SCALE_AREA_AVERAGING);
            g.drawImage(small, (i % COLS) * CELL, (i / COLS) * CELL, null);
            tsv.append(i).append('\t').append(e.hex()).append('\t').append(e.group()).append('\t')
                    .append(e.visible() ? 1 : 0).append('\t').append(e.name()).append('\n');
            row.appendCodePoint(PUA + i);
            if (row.codePointCount(0, row.length()) == COLS) {
                charRows.add(row.toString());
                row.setLength(0);
            }
        }
        if (!row.isEmpty()) {
            // A bitmap font wants every row the same length: pad with "no glyph" (U+0000).
            while (row.codePointCount(0, row.length()) < COLS) row.append('\u0000');
            charRows.add(row.toString());
        }
        g.dispose();

        Path tex = out.resolve("assets/modernchat/textures/font/emoji.png");
        Files.createDirectories(tex.getParent());
        ImageIO.write(sheet, "png", tex.toFile());

        // Variation selectors and the zero-width joiner take no space (the game would draw a box).
        StringBuilder json = new StringBuilder("{\n  \"providers\": [\n"
                + "    {\n      \"type\": \"space\",\n      \"advances\": {\"\\ufe0e\": 0, \"\\ufe0f\": 0, \"\\u200d\": 0}\n    },\n"
                + "    {\n      \"type\": \"bitmap\",\n"
                + "      \"file\": \"modernchat:font/emoji.png\",\n      \"ascent\": 7,\n      \"height\": 8,\n      \"chars\": [\n");
        for (int r = 0; r < charRows.size(); r++) {
            json.append("        \"");
            charRows.get(r).codePoints().forEach(cp -> {
                if (cp > 0xFFFF) {
                    for (char c : Character.toChars(cp)) json.append(String.format("\\u%04x", (int) c));
                } else {
                    json.append(String.format("\\u%04x", cp));
                }
            });
            json.append('"').append(r < charRows.size() - 1 ? "," : "").append('\n');
        }
        json.append("      ]\n    }\n  ]\n}\n");
        Path font = out.resolve("assets/modernchat/font/emoji.json");
        Files.createDirectories(font.getParent());
        Files.writeString(font, json.toString());
        Files.writeString(out.resolve("assets/modernchat/emoji_data.tsv"), tsv.toString());
        System.out.println(entries.size() + " emoji, sheet " + sheet.getWidth() + "x" + sheet.getHeight());
    }

    /** A bitmap font sheet whose glyphs are the emoji's own code points. */
    static void writeSheet(List<Entry> list, Path texture, Path fontJson, String file, boolean unused) throws IOException {
        int rows = (list.size() + COLS - 1) / COLS;
        BufferedImage sheet = new BufferedImage(COLS * CELL, rows * CELL, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = sheet.createGraphics();
        List<int[]> rowCps = new ArrayList<>();
        int[] row = new int[COLS];
        for (int i = 0; i < list.size(); i++) {
            BufferedImage src = ImageIO.read(list.get(i).file().toFile());
            g.drawImage(src.getScaledInstance(CELL, CELL, Image.SCALE_AREA_AVERAGING), (i % COLS) * CELL, (i / COLS) * CELL, null);
            row[i % COLS] = Integer.parseInt(list.get(i).hex(), 16);
            if (i % COLS == COLS - 1 || i == list.size() - 1) {
                rowCps.add(row);
                row = new int[COLS];
            }
        }
        g.dispose();
        Files.createDirectories(texture.getParent());
        ImageIO.write(sheet, "png", texture.toFile());
        StringBuilder json = new StringBuilder("{\n  \"providers\": [\n"
                + "    {\n      \"type\": \"space\",\n      \"advances\": {\"\\ufe0e\": 0, \"\\ufe0f\": 0, \"\\u200d\": 0}\n    },\n"
                + "    {\n      \"type\": \"bitmap\",\n"
                + "      \"file\": \"" + file + "\",\n      \"ascent\": 7,\n      \"height\": 8,\n      \"chars\": [\n");
        for (int r = 0; r < rowCps.size(); r++) {
            json.append("        \"");
            for (int cp : rowCps.get(r)) {
                for (char c : Character.toChars(cp)) json.append(String.format("\\u%04x", (int) c));
            }
            json.append('"').append(r < rowCps.size() - 1 ? "," : "").append('\n');
        }
        json.append("      ]\n    }\n  ]\n}\n");
        Files.createDirectories(fontJson.getParent());
        Files.writeString(fontJson, json.toString());
    }
}
