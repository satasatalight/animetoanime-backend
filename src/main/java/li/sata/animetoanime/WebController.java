package li.sata.animetoanime;

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import li.sata.animetoanime.genericmodels.Anime;
import li.sata.animetoanime.genericmodels.Character;
import li.sata.animetoanime.genericmodels.EntryCompositeKey;
import li.sata.animetoanime.genericmodels.Staff;
import li.sata.animetoanime.genericmodels.VoiceActor;
import li.sata.animetoanime.repomodels.DailyData;

class AnimeSummary {
    public int id;
    public String name;
    public String imageUrl;

    AnimeSummary(Anime a) {
        this.id = a.entryId;
        this.name = a.name;
        this.imageUrl = a.imageUrl;
    }

    public static AnimeSummary toSummary(Anime a) {
        return new AnimeSummary(a);
    }
}

class StaffSummary {
    public int id;
    public String name;
    public String imageUrl;
    public boolean isVoiceActor = false;

    StaffSummary(Staff s) {
        if (s instanceof VoiceActor)
            isVoiceActor = true;
        this.id = s.entryId;
        this.name = s.name;
        this.imageUrl = s.imageUrl;
    }

    public static StaffSummary toSummary(Staff s) {
        return new StaffSummary(s);
    }
}


@RestController
public class WebController {
    AnimeToAnimeService service;
    StaffRepository staffRepo;
    AnimeRepository animeRepo;
    
    private String cronPassword = System.getenv("A2A_CRON_PASSWORD");

    WebController(AnimeToAnimeService t, StaffRepository s, AnimeRepository a){
        service = t;
        staffRepo = s;
        animeRepo = a;
    }

    // return list of anime a staff member worked on
    // (staff perspective)
    @CrossOrigin
    @GetMapping("/anime/list")
    public List<AnimeSummary> getStaffAnime(@RequestParam int id) {
        return service.getStaffAnime(id).list.stream()
            .map(AnimeSummary::toSummary).toList();
    }
    
    // return list of staff that worked on an anime
    // (anime perspective)
    @CrossOrigin
    @GetMapping("/staff/list")
    public List<StaffSummary> getAnimeStaff(@RequestParam int id) {
        return service.getAnimeStaff(id).list.stream()
            .map(StaffSummary::toSummary).toList();
    }

    class AnimeRoles {
        public List<String> roles;

        public AnimeRoles(Anime a) {
            roles = a.role;
        }
    }

    // return a staff member's roles on an anime
    // (from staff member's position) (sourceId of staff, entryId of anime)
    @CrossOrigin 
    @GetMapping ("/anime/roles")
    public AnimeRoles getAnimeRoles(@RequestParam int entryId, @RequestParam int sourceId) {
        Anime a = animeRepo.findById(new EntryCompositeKey(entryId, sourceId)).orElse(null);

        if (a != null)
            return new AnimeRoles(a);
        else 
            return null;
    }

    class StaffCredits {
        public List<String> credits;

        public StaffCredits(Staff s) {
            credits = s.positions;
        }
    }

    // return a staff member's credits on an anime
    // (from anime's position) (sourceId of anime, entryId of staff)
    @CrossOrigin 
    @GetMapping ("/staff/credits")
    public StaffCredits getStaffCredits(@RequestParam int entryId, @RequestParam int sourceId) {
        Staff s = staffRepo.findById(new EntryCompositeKey(entryId, sourceId)).orElse(null);

        if (s != null)
            return new StaffCredits(s);
        else 
            return null;
    }

    class VACharacters {
        public List<Character> characters;

        public VACharacters(VoiceActor v) {
            characters = v.characters;
        }
    }

    // return a voice actor's credits on an anime
    // (from anime's position) (sourceId of anime, entryId of voice actor)
    @CrossOrigin 
    @GetMapping ("/staff/characters")
    public VACharacters getVACharacters(@RequestParam int sourceId, @RequestParam int entryId) {
        VoiceActor v = (VoiceActor) staffRepo.findById(new EntryCompositeKey(entryId, sourceId)).orElse(null);

        if (v != null)
            return new VACharacters(v);
        else 
            return null;
    }
    
    @CrossOrigin
    @GetMapping("/daily")
    public DailyData getDailyGame(@RequestParam LocalDate date) {
        return service.getDailyData(date);
    }
    
    @GetMapping("/cron")
    public ResponseEntity<?> generateNewDailyGame(
        @RequestHeader(value="authorization") String authorization, @RequestParam(required = false) LocalDate date) {
        if(authorization.equals(cronPassword)) {
            if(date != null)
                CompletableFuture.runAsync(() -> service.generateDailyData(date));
            else
                CompletableFuture.runAsync(() -> service.generateDailyData());

            return new ResponseEntity<>(HttpStatus.OK);
        }
        return new ResponseEntity<>(HttpStatus.BAD_REQUEST);
    }
}
