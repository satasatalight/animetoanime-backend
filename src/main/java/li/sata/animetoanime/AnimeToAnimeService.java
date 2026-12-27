package li.sata.animetoanime;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.CompletableFuture;

import org.springframework.stereotype.Service;

import li.sata.animetoanime.genericmodels.Anime;
import li.sata.animetoanime.genericmodels.Entry;
import li.sata.animetoanime.genericmodels.Staff;
import li.sata.animetoanime.genericmodels.VoiceActor;
import li.sata.animetoanime.repomodels.DailyData;

@Service
public class AnimeToAnimeService {
    AnimeService animeService;
    AnimeRepository animeRepo;
    StaffRepository staffRepo;
    DailyDataRepository dailyRepo;

    public AnimeToAnimeService(AnimeService service, AnimeRepository a, StaffRepository s, DailyDataRepository d) {
      this.animeService = service;
      this.animeRepo = a;
      this.staffRepo = s;
      this.dailyRepo = d;
    }

    public void generateDailyData() {
        generateDailyData(new DailyData());
    }

    public void generateDailyData(LocalDate d) {
        generateDailyData(new DailyData(d));
    }

    public void generateDailyData(DailyData nextDailyData){
        System.out.println("Generating for " + nextDailyData.date);

        // delete two day old dailydata
        dailyRepo.deleteByDateLessThan(DailyData.currentWorkingDate().minusDays(2));
        
        // clear two day old cache in anime and staff repos
        animeRepo.deleteAllByCreationLessThan(LocalDate.now().minusDays(2));
        staffRepo.deleteAllByCreationLessThan(LocalDate.now().minusDays(2));

        // get two random anime
        Anime anime1 = animeService.getRandomAnime();
        Anime anime2 = animeService.getRandomAnime();

        System.out.println("got " + anime1.name + " and " + anime2.name);

        // calculate shortest path 
        List<Entry> shortestPath = this.findShortestPath(anime1, anime2);

        for(Entry e : shortestPath)
            System.out.println(e.name + " -> ");
        
        // save to dailydata object
        nextDailyData.anime1 = anime1;
        nextDailyData.anime2 = anime2;
        nextDailyData.shortestPath = shortestPath;

        // store in database
        dailyRepo.save(nextDailyData);
    }

    public List<Entry> findShortestPath(Anime anime1, Anime anime2){
        List<Entry> res;

        // managing all database saves
        ArrayList<CompletableFuture<Void>> allFutures = new ArrayList<>();

        // get staff lists for both anime
        StaffFuture f1 = getAnimeStaff(anime1.entryId);
         if (f1.future != null) allFutures.add(f1.future);
		List<Staff> staffList1 = f1.list;

        StaffFuture f2 = getAnimeStaff(anime2.entryId);
        if (f2.future != null) allFutures.add(f2.future);
		List<Staff> staffList2 = f2.list;

        // if both are unreachable, give up on search
        if(staffList1.isEmpty() && staffList2.isEmpty())
            return null;

        // start at reachable anime
        else if(staffList1.isEmpty())
            res = searchShortestPath(anime2, anime1, allFutures);
        else if(staffList2.isEmpty())
            res = searchShortestPath(anime1, anime2, allFutures);

        // if both are reachable,
        else{
            // create deep copy of staff list1
            ArrayList<Staff> intersection = new ArrayList<>();
            for (Staff staff : staffList1) {
                if (staff instanceof VoiceActor)
                    intersection.add(new VoiceActor((VoiceActor) staff));
                else 
                    intersection.add(new Staff(staff));
            }

            // check for an overlapping staff member
            intersection.retainAll(staffList2);

            // shortcut answer if both staff lists contain a matching member
            if(!intersection.isEmpty())
                res = Arrays.asList(anime1, intersection.get(0), anime2);
            else {
                // otherwise, start at smaller list
                if(staffList2.size() > staffList1.size())
                    res = searchShortestPath(anime1, anime2, allFutures);
                else 
                    res = searchShortestPath(anime2, anime1, allFutures);
            }
        }

        // wait for all database saves to complete
        CompletableFuture.allOf(
            allFutures.toArray(new CompletableFuture[allFutures.size()])
        ).join();

        return res;
    }

    private List<Entry> searchShortestPath(Anime start, Anime end, ArrayList<CompletableFuture<Void>> allFutures){
        Queue<Anime> animeQueue = new LinkedList<>();

        HashMap<Integer, Staff> animeParentMap = new HashMap<>(); 
        HashMap<Integer, Anime> staffParentMap = new HashMap<>();

        animeParentMap.put(start.entryId, null);
        animeQueue.add(start);

        while(!animeQueue.isEmpty()){
            Anime curAnime = animeQueue.poll();

            System.out.println("Visting Anime: " + curAnime.name);

            StaffFuture sf = getAnimeStaff(curAnime.entryId);
            if (sf.future != null) allFutures.add(sf.future);
            List<Staff> animeStaff = sf.list;

            // jaikan returned a 500 http error:
            // add anime to the back of the queue to try again later
            if(animeStaff == null){
                animeQueue.add(curAnime);
                continue;
            }

            Queue<Staff> staffQueue = new LinkedList<>();

            // fill staff queue with current anime's staff list
            for(Staff staffMember : animeStaff){
                // skip already visited staff
                if(staffParentMap.containsKey(staffMember.entryId))
                    continue;
                
                // add curAnime as parent and place in queue
                staffParentMap.put(staffMember.entryId, curAnime);
                staffQueue.add(staffMember);
            }

            int queueLength = staffQueue.size();

            // check each staff member for connections to final series
            for(int i = 0; !staffQueue.isEmpty(); i++){
                Staff curStaff = staffQueue.poll();

                System.out.println("Visting Staff: " + curStaff.name);

                AnimeFuture af = getStaffAnime(curStaff.entryId);
                if (af.future != null) allFutures.add(af.future);
                List<Anime> staffAnimes = af.list;

                // if repo returned an error (null value), 
                if(staffAnimes == null){
                    // if we're going thru the queue for the first time,
                    // put staff to the back of the queue to try again later
                    if(i < queueLength)
                        staffQueue.add(curStaff);
                    
                    // otherwise, skip entry
                    continue;
                }

                // if end anime is in staff list, 
                // connect and return path
                if(staffAnimes.contains(end)){
                    animeParentMap.put(end.entryId, curStaff);
                    return reconstructPath(animeParentMap, staffParentMap, end);
                }

                // otherwise, 
                // add all anime to the queue to explore next
                for(Anime staffAnime : staffAnimes){
                    // skip already explored anime
                    if(animeParentMap.containsKey(staffAnime.entryId))
                        continue;

                    // add curstaff as parent and place in queue
                    animeParentMap.put(staffAnime.entryId, curStaff);
                    animeQueue.add(staffAnime);
                }
            }
        }

        return null;
    }

    private List<Entry> reconstructPath(HashMap<Integer, Staff> animeMap, HashMap<Integer, Anime> staffMap, Anime end){
        List<Entry> path = new ArrayList<>();
        Entry current = end;

        while(current != null){
            path.add(0, current);

            if(current instanceof Anime)
                current = animeMap.get(current.entryId);
            
            else
                current = staffMap.get(current.entryId);
        }

        return path;
    }

    public DailyData getDailyData(LocalDate date){
        return dailyRepo.findById(date).orElse(null);
    }

    class StaffFuture {
        public CompletableFuture<Void> future = null;
        public List<Staff> list;
    }

    public StaffFuture getAnimeStaff(int id){
        StaffFuture res = new StaffFuture();
        List<Staff> list = staffRepo.findAllBySourceId(id);

        if (list == null || list.isEmpty()) {
            list = animeService.getAnimeStaff(id);

            final List<Staff> finalRes = list;
            if(list != null)
                res.future = CompletableFuture.runAsync(() -> staffRepo.saveAll(finalRes));
        }

        res.list = list;

        return res;
    }

    class AnimeFuture {
        public CompletableFuture<Void> future = null;
        public List<Anime> list;
    }

    public AnimeFuture getStaffAnime(int id){
        AnimeFuture res = new AnimeFuture();
        List<Anime> list = animeRepo.findAllBySourceId(id);

        if(list == null || list.isEmpty()) {
            list = animeService.getStaffAnime(id);

            final List<Anime> finalRes = list;
            if(list != null)
                res.future = CompletableFuture.runAsync(() -> animeRepo.saveAll(finalRes));
        }

        res.list = list;

        return res;
    }

    public void addToAverageScore(int score){

    }
}
