package com.playgrid.social.api;

import static com.playgrid.shared.db.SqlUuid.get;
import com.playgrid.shared.error.ApiException;
import com.playgrid.shared.security.CurrentUser;
import com.playgrid.social.application.SportPhotos;
import com.playgrid.team.application.TeamService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.List;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/teams/{team}/albums")
public class TeamAlbumController {
    private final JdbcTemplate db;
    private final TeamService teams;
    private final SportPhotos photos;

    public TeamAlbumController(JdbcTemplate db,TeamService teams,SportPhotos photos) {
        this.db=db;
        this.teams=teams;
        this.photos=photos;
    }

    public record Upload(@NotNull UUID id,@NotBlank @Size(max=80) String album,
                         @NotBlank @Size(max=160) String caption,boolean membersOnly,
                         @NotBlank @Size(max=699052) String photo) {}
    public record Item(UUID id,String album,String caption,boolean membersOnly,
                       boolean featured,boolean cover,String createdAt) {}
    public record Update(boolean featured,boolean cover) {}

    private UUID manager(UUID team) {
        UUID actor=CurrentUser.require().userId();
        teams.requireOfficialRepresentative(teams.requireTeam(team),actor);
        return actor;
    }

    @GetMapping
    public List<Item> list(@PathVariable UUID team,@RequestParam(defaultValue="0") int offset) {
        boolean member=teams.isPermanentActiveMember(team,CurrentUser.require().userId());
        if(offset<0) throw ApiException.badRequest("INVALID_OFFSET","Choose a valid page.");
        return db.query("""
                SELECT id,album,caption,members_only,featured,cover,created_at FROM team_album_photos
                WHERE team_id=? AND (NOT members_only OR ?) ORDER BY created_at DESC,id LIMIT 48 OFFSET ?
                """,(r,i)->new Item(get(r,"id"),r.getString("album"),r.getString("caption"),
                r.getBoolean("members_only"),r.getBoolean("featured"),r.getBoolean("cover"),
                r.getTimestamp("created_at").toInstant().toString()),team,member,offset);
    }

    @GetMapping(value="/{id}", produces=MediaType.IMAGE_JPEG_VALUE)
    public ResponseEntity<byte[]> image(@PathVariable UUID team,@PathVariable UUID id,
                                         @RequestParam(defaultValue="true") boolean thumb) {
        boolean member=teams.isPermanentActiveMember(team,CurrentUser.require().userId());
        var image=db.queryForList("""
                SELECT IF(?,thumbnail,jpeg) FROM team_album_photos
                WHERE team_id=? AND id=? AND (NOT members_only OR ?)
                """,byte[].class,thumb,team,id,member);
        if(image.isEmpty()) throw ApiException.notFound("PHOTO_MISSING","Photo unavailable.");
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(image.get(0));
    }

    @PostMapping
    @Transactional
    public UUID upload(@PathVariable UUID team,@Valid @RequestBody Upload req) {
        UUID actor=manager(team);
        db.queryForObject("SELECT id FROM teams WHERE id=? FOR UPDATE",UUID.class,team);
        var old=db.queryForList("SELECT uploader_id FROM team_album_photos WHERE team_id=? AND id=? FOR UPDATE",
                UUID.class,team,req.id());
        if(!old.isEmpty()){
            if(!actor.equals(old.get(0))) throw ApiException.conflict("PHOTO_ID","Choose another photo ID.");
            return req.id();
        }
        byte[] clean=photos.sanitise(req.photo());
        db.update("""
                INSERT INTO team_album_photos(id,team_id,uploader_id,album,caption,members_only,thumbnail,jpeg)
                VALUES (?,?,?,?,?,?,?,?)
                """,req.id(),team,actor,req.album().trim(),req.caption().trim(),req.membersOnly(),thumbnail(clean),clean);
        return req.id();
    }

    private static byte[] thumbnail(byte[] clean) {
        try {
            var image=ImageIO.read(new ByteArrayInputStream(clean));
            double scale=Math.min(1,320.0/Math.max(image.getWidth(),image.getHeight()));
            var small=new BufferedImage(Math.max(1,(int)(image.getWidth()*scale)),
                    Math.max(1,(int)(image.getHeight()*scale)),BufferedImage.TYPE_INT_RGB);
            var graphics=small.createGraphics();
            try {
                graphics.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,
                        java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                graphics.drawImage(image,0,0,small.getWidth(),small.getHeight(),null);
            } finally { graphics.dispose(); }
            var bytes=new ByteArrayOutputStream();
            ImageIO.write(small,"jpeg",bytes);
            return bytes.toByteArray();
        } catch(IOException ex) {
            throw ApiException.badRequest("INVALID_PHOTO","Unable to process this photo.");
        }
    }

    @PutMapping("/{id}")
    @Transactional
    @org.springframework.web.bind.annotation.ResponseStatus(HttpStatus.NO_CONTENT)
    public void feature(@PathVariable UUID team,@PathVariable UUID id,@RequestBody Update update) {
        manager(team);
        db.queryForObject("SELECT id FROM teams WHERE id=? FOR UPDATE",UUID.class,team);
        if(update.cover()) db.update("""
                UPDATE team_album_photos p JOIN team_album_photos chosen
                  ON p.team_id=chosen.team_id AND p.album=chosen.album AND p.members_only=chosen.members_only
                SET p.cover=FALSE WHERE chosen.id=? AND chosen.team_id=?
                """,id,team);
        if(db.update("UPDATE team_album_photos SET featured=?,cover=? WHERE team_id=? AND id=?",
                update.featured(),update.cover(),team,id)==0)
            throw ApiException.notFound("PHOTO_MISSING","Photo unavailable.");
    }

    @DeleteMapping("/{id}")
    @Transactional
    @org.springframework.web.bind.annotation.ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID team,@PathVariable UUID id) {
        manager(team);
        if(db.update("DELETE FROM team_album_photos WHERE team_id=? AND id=?",team,id)==0)
            throw ApiException.notFound("PHOTO_MISSING","Photo unavailable.");
    }
}
