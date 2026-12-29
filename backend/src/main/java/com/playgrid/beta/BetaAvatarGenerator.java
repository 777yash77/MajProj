package com.playgrid.beta;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Iterator;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageOutputStream;

/**
 * Pure-JDK deterministic JPEG generator for synthetic Beta Bot User avatars,
 * sports-themed profile covers, and team/club crests. Zero external APIs or scraping.
 */
public final class BetaAvatarGenerator {
    private static final Color[][] PALETTES = {
            {new Color(0x0F, 0x3D, 0x2E), new Color(0x2E, 0x8B, 0x57), new Color(0xC5, 0xF5, 0x42)},
            {new Color(0x10, 0x25, 0x42), new Color(0x1E, 0x5F, 0x8A), new Color(0x7C, 0xD4, 0xFD)},
            {new Color(0x3B, 0x1D, 0x36), new Color(0x8E, 0x2E, 0x54), new Color(0xFF, 0xB7, 0x4D)},
            {new Color(0x1F, 0x29, 0x37), new Color(0x37, 0x41, 0x51), new Color(0xA3, 0xE6, 0x35)},
            {new Color(0x14, 0x3A, 0x52), new Color(0x0D, 0x73, 0x77), new Color(0x32, 0xE0, 0xC4)},
            {new Color(0x4A, 0x25, 0x11), new Color(0xB4, 0x53, 0x09), new Color(0xFD, 0xE6, 0x8A)},
            {new Color(0x2D, 0x1E, 0x4F), new Color(0x5B, 0x21, 0xB6), new Color(0xC4, 0xB5, 0xFD)},
            {new Color(0x45, 0x0A, 0x0A), new Color(0xB9, 0x1C, 0x1C), new Color(0xFC, 0xA5, 0xA5)},
            {new Color(0x06, 0x4E, 0x3B), new Color(0x05, 0x96, 0x69), new Color(0xA7, 0xF3, 0xD0)},
            {new Color(0x1E, 0x29, 0x3B), new Color(0x33, 0x41, 0x55), new Color(0xF5, 0x9E, 0x0B)}
    };

    private BetaAvatarGenerator() {}

    public static byte[] avatar(int index, String initials, String sport) {
        int size = 160;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        setup(g);

        Color[] p = PALETTES[Math.abs(index) % PALETTES.length];
        int variant = (Math.abs(index) / PALETTES.length) % 10;
        Color c1 = shift(p[0], (variant - 5) * 6);
        Color c2 = shift(p[1], (5 - variant) * 7);
        Color accent = p[2];

        g.setPaint(new GradientPaint(0, 0, c1, size, size, c2));
        g.fillRect(0, 0, size, size);

        // Unique geometric athletic jersey motif per index
        g.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 48));
        switch (index % 5) {
            case 0 -> {
                g.fillOval(-20, -20, 110, 110);
                g.fillOval(90, 95, 90, 90);
            }
            case 1 -> {
                for (int x = -40; x < size + 40; x += 26) {
                    g.fillPolygon(new int[]{x, x + 12, x + 42, x + 30}, new int[]{0, 0, size, size}, 4);
                }
            }
            case 2 -> {
                g.setStroke(new BasicStroke(6));
                g.drawOval(16, 16, size - 32, size - 32);
                g.drawLine(0, size / 2, size, size / 2);
            }
            case 3 -> {
                g.fillPolygon(new int[]{80, 150, 80, 10}, new int[]{10, 80, 150, 80}, 4);
            }
            default -> {
                g.fillRect(0, 112, size, 48);
                g.setStroke(new BasicStroke(4));
                g.drawRect(14, 14, size - 28, size - 28);
            }
        }

        // Accent ring + bold initials
        g.setColor(accent);
        g.setStroke(new BasicStroke(4));
        g.drawOval(10, 10, size - 20, size - 20);

        String txt = (initials == null || initials.isBlank()) ? "PG" : initials.toUpperCase();
        g.setColor(Color.WHITE);
        g.setFont(new Font("SansSerif", Font.BOLD, 56));
        FontMetrics fm = g.getFontMetrics();
        int tx = (size - fm.stringWidth(txt)) / 2;
        int ty = (size - fm.getHeight()) / 2 + fm.getAscent();
        g.drawString(txt, tx, ty);

        // Sport corner dot indicator
        g.setColor(accent);
        g.fillOval(size - 34, size - 34, 16, 16);
        g.setColor(c1);
        g.setStroke(new BasicStroke(2));
        g.drawOval(size - 34, size - 34, 16, 16);

        g.dispose();
        return toJpeg(img, 0.80f);
    }

    public static byte[] cover(int index, String sport, String city) {
        int w = 640, h = 240;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        setup(g);

        Color[] p = PALETTES[Math.abs(index + 3) % PALETTES.length];
        Color bg1 = shift(p[0], ((index % 7) - 3) * 8);
        Color bg2 = shift(p[1], ((index % 5) - 2) * 8);
        Color line = new Color(255, 255, 255, 58);

        g.setPaint(new GradientPaint(0, 0, bg1, w, h, bg2));
        g.fillRect(0, 0, w, h);

        // Stadium floodlight glow
        g.setColor(new Color(p[2].getRed(), p[2].getGreen(), p[2].getBlue(), 42));
        int lx = 80 + ((index * 97) % 480);
        g.fillOval(lx - 140, -110, 280, 240);

        // Stylized sport court/pitch markings
        g.setColor(line);
        g.setStroke(new BasicStroke(2.5f));
        String sp = sport == null ? "FOOTBALL" : sport.toUpperCase();
        switch (sp) {
            case "CRICKET" -> {
                g.drawRect(250, 40, 140, 160);
                g.fillRect(306, 56, 28, 128);
                g.setColor(p[2]);
                g.drawLine(312, 62, 328, 62);
                g.drawLine(312, 178, 328, 178);
            }
            case "BADMINTON", "TABLE_TENNIS", "TENNIS" -> {
                g.drawRect(90, 32, 460, 176);
                g.drawLine(320, 32, 320, 208);
                g.drawLine(90, 120, 550, 120);
                g.drawLine(170, 32, 170, 208);
                g.drawLine(470, 32, 470, 208);
            }
            case "BASKETBALL" -> {
                g.drawRect(60, 24, 520, 192);
                g.drawOval(265, 65, 110, 110);
                g.drawLine(320, 24, 320, 216);
                g.drawArc(-40, 25, 200, 190, -90, 180);
                g.drawArc(480, 25, 200, 190, 90, 180);
            }
            case "VOLLEYBALL" -> {
                g.drawRect(100, 34, 440, 172);
                for (int y = 34; y <= 206; y += 28) g.drawLine(320 - 12, y, 320 + 12, y);
                g.drawLine(320, 20, 320, 220);
                g.drawLine(220, 34, 220, 206);
                g.drawLine(420, 34, 420, 206);
            }
            default -> { // Football / Hockey pitch
                g.drawRect(44, 24, 552, 192);
                g.drawLine(320, 24, 320, 216);
                g.drawOval(260, 60, 120, 120);
                g.drawRect(44, 68, 72, 104);
                g.drawRect(524, 68, 72, 104);
            }
        }

        // Subtle label
        g.setColor(new Color(255, 255, 255, 190));
        g.setFont(new Font("SansSerif", Font.BOLD, 16));
        String caption = sp.replace('_', ' ') + "  ·  " + (city == null ? "TAMIL NADU" : city.toUpperCase());
        g.drawString(caption, 28, h - 22);

        g.dispose();
        return toJpeg(img, 0.78f);
    }

    public static byte[] emblem(int index, String label, String sport) {
        return avatar(index + 23, label, sport);
    }

    private static void setup(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }

    private static Color shift(Color c, int delta) {
        int r = Math.max(0, Math.min(255, c.getRed() + delta));
        int gr = Math.max(0, Math.min(255, c.getGreen() + delta));
        int b = Math.max(0, Math.min(255, c.getBlue() + delta));
        return new Color(r, gr, b);
    }

    private static byte[] toJpeg(BufferedImage img, float quality) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
            ImageWriter writer = writers.next();
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(quality);
            writer.setOutput(new MemoryCacheImageOutputStream(out));
            writer.write(null, new IIOImage(img, null, null), param);
            writer.dispose();
            return out.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed generating JPEG asset", ex);
        }
    }
}
