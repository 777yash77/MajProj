package com.playgrid.social.application;

import com.playgrid.shared.db.SqlUuid;
import com.playgrid.shared.error.ApiException;
import com.playgrid.team.application.TeamService;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class SportPhotos {
    private final JdbcTemplate db;
    private final TeamService teams;

    public SportPhotos(JdbcTemplate db, TeamService teams) {
        this.db = db;
        this.teams = teams;
    }

    public void attach(UUID author, UUID post, UUID gallery, String audience, String description, String encoded) {
        if (!Set.of("DISTRICT", "STATE", "NATIONAL").contains(audience)) {
            throw ApiException.badRequest("PUBLIC_PHOTO_ONLY", "Only public posts support photos.");
        }
        if (description == null || description.isBlank()) {
            throw ApiException.badRequest("PHOTO_DESCRIPTION", "Describe the photo for screen reader users.");
        }
        if (gallery != null) teams.requireOfficialRepresentative(teams.requireTeam(gallery), author);
        db.update("INSERT INTO public_sport_photos(post_id, gallery_team_id, description, jpeg) VALUES (?,?,?,?)",
                post, gallery, description.trim(), sanitise(encoded));
    }

    // Decode only a bounded JPEG and write fresh pixels without input metadata, GPS or trailing bytes.
    public byte[] sanitise(String encoded) {
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(encoded)))) {
            var reader = ImageIO.getImageReadersByFormatName("JPEG").next();
            try {
                reader.setInput(input, true, true);
                if (reader.getWidth(0) > 1024 || reader.getHeight(0) > 1024) throw new IOException();
                BufferedImage image = reader.read(0);
                var output = new ByteArrayOutputStream();
                if (!ImageIO.write(image, "jpeg", output) || output.size() > 524288) throw new IOException();
                return output.toByteArray();
            } finally {
                reader.dispose();
            }
        } catch (IOException | IllegalArgumentException ex) {
            throw ApiException.badRequest("INVALID_PHOTO", "Choose a valid JPEG up to 1024 pixels per side.");
        }
    }

    public byte[] read(UUID post) {
        return db.query("""
                SELECT f.jpeg FROM public_sport_photos f JOIN posts p ON p.id=f.post_id
                 WHERE p.deleted_at IS NULL AND p.id=? AND p.audience IN ('DISTRICT','STATE','NATIONAL')
                """, (r,i) -> r.getBytes(1), post).stream().findFirst()
                .orElseThrow(() -> ApiException.notFound("PHOTO_UNAVAILABLE", "Photo unavailable."));
    }

    public record Photo(UUID id, String description) {}

    public List<Photo> gallery(UUID team) {
        return db.query("""
                SELECT p.id, f.description FROM public_sport_photos f JOIN posts p ON p.id=f.post_id
                 WHERE f.gallery_team_id=? AND p.deleted_at IS NULL AND p.audience IN ('DISTRICT','STATE','NATIONAL')
                 ORDER BY p.created_at DESC LIMIT 12
                """, (r,i) -> new Photo(SqlUuid.get(r, 1),r.getString(2)), team);
    }
}
