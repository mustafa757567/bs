package dono;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayDeque;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class DonoMod implements ClientModInitializer {
    /** Bu miktar ve ustu animasyon gosterir. */
    static final double MIN = 10_000_000;
    static final long DURATION = 4500;

    // Satir basindan eslesir: oyuncularin chat'e yazdigi sahte mesajlar tetiklemez.
    static final Pattern PAY = Pattern.compile(
            "^\\s*(\\.?\\w{1,16}) paid you \\$\\s*([\\d.,]+)\\s*([KMBT]?)\\.?\\s*$",
            Pattern.CASE_INSENSITIVE);

    record Dono(String name, double amount) {}

    private final ArrayDeque<Dono> queue = new ArrayDeque<>();
    private Dono current;
    private long start;
    private String lastMsg = "";
    private long lastAt;

    @Override
    public void onInitializeClient() {
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> onMessage(message.getString()));

        // Test: /dono 10m  /dono 50m  /dono 100m  (sunucuya gonderilmez)
        ClientSendMessageEvents.ALLOW_COMMAND.register(command -> {
            if (!command.startsWith("dono ")) return true;
            Matcher m = PAY.matcher("TestOyuncu paid you $" + command.substring(5).trim());
            if (m.matches()) add(m);
            return false;
        });

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("donutdono", "alert"), this::render);
    }

    private void onMessage(String raw) {
        String text = raw.replaceAll("§.", "");
        Matcher m = PAY.matcher(text);
        if (!m.matches()) return;
        // Ayni mesaj hem chat'e hem action bar'a gelirse bir kez say.
        long now = System.currentTimeMillis();
        if (text.equals(lastMsg) && now - lastAt < 500) return;
        lastMsg = text;
        lastAt = now;
        add(m);
    }

    private void add(Matcher m) {
        double value;
        try {
            value = Double.parseDouble(m.group(2).replace(",", ""));
        } catch (NumberFormatException e) {
            return;
        }
        value *= switch (m.group(3).toUpperCase(Locale.ROOT)) {
            case "K" -> 1e3;
            case "M" -> 1e6;
            case "B" -> 1e9;
            case "T" -> 1e12;
            default -> 1;
        };
        if (value >= MIN) queue.add(new Dono(m.group(1), value));
    }

    private static String format(double v) {
        String[] units = {"M", "B", "T"};
        double n = v / 1e6;
        int i = 0;
        while (n >= 1000 && i < 2) { n /= 1000; i++; }
        String s = String.format(Locale.ROOT, "%.1f", n).replace(".0", "");
        return "$" + s + units[i];
    }

    private void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        long now = System.currentTimeMillis();
        if (current != null && now - start > DURATION) current = null;
        if (current == null) {
            current = queue.poll();
            if (current == null) return;
            start = now;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(
                    SoundEvents.PLAYER_LEVELUP, current.amount() >= 1e8 ? 0.7f : 1.0f));
        }

        long t = now - start;
        float fade = Math.min(1f, Math.min(t / 200f, (DURATION - t) / 600f));
        int alpha = (int) (255 * Math.max(0, fade));
        if (alpha < 8) return;

        // 0 = altin (10M), 1 = aurora (50M), 2 = buz (100M+)
        int tier = current.amount() >= 1e8 ? 2 : current.amount() >= 5e7 ? 1 : 0;
        int main = new int[]{0xFFC928, 0x35F5C0, 0xC8F4FF}[tier];
        int second = new int[]{0xFF8A00, 0xE944E0, 0x35B8FF}[tier];
        int w = g.guiWidth(), h = g.guiHeight();

        // Ekran tonu (100M+ daha yogun)
        int tint = (alpha * (tier == 2 ? 130 : 50) / 255) << 24 | (second & 0xFFFFFF);
        g.fillGradient(0, 0, w, h / 2, tint, second & 0xFFFFFF);

        // Parcaciklar: altin damlasi / isik / kar
        for (int i = 0; i < 70; i++) {
            int x = Math.floorMod(i * 7919, w);
            float speed = 0.03f + (i % 7) * 0.012f;
            int y = (int) ((Math.floorMod(i * 3571, h) + t * speed) % h);
            int size = 1 + i % 3;
            g.fill(x, y, x + size, y + size * (tier == 0 ? 3 : 1),
                    alpha << 24 | (i % 2 == 0 ? main : second));
        }

        // Ziplayarak buyume
        float p = Math.min(1f, t / 450f) - 1;
        float pop = 1 + 2.7f * p * p * p + 1.7f * p * p;
        Font font = Minecraft.getInstance().font;
        String amount = format(current.amount());
        float big = Math.min(7f, w * 0.7f / font.width(amount)) * Math.max(0.05f, pop);

        g.pose().pushMatrix();
        g.pose().translate(w / 2f, h * 0.27f);
        g.pose().scale(big, big);
        int x = -font.width(amount) / 2;
        for (int i = 0; i < amount.length(); i++) {
            String c = String.valueOf(amount.charAt(i));
            boolean alt = tier == 1 ? (i + t / 150) % 2 == 0 : false;
            // 3D derinlik
            g.text(font, c, x + 1, -3, alpha << 24 | (((alt ? main : second) >> 1) & 0x7F7F7F), false);
            g.text(font, c, x, -4, alpha << 24 | (alt ? second : main), false);
            x += font.width(c);
        }
        g.pose().popMatrix();

        g.pose().pushMatrix();
        g.pose().translate(w / 2f, h * 0.27f + 5 * big + 6);
        g.pose().scale(2.5f, 2.5f);
        g.centeredText(font, current.name(), 0, 0, alpha << 24 | 0xFFFFFF);
        g.pose().popMatrix();
    }
}
