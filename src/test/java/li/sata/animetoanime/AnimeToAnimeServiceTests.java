package li.sata.animetoanime;

import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import li.sata.animetoanime.genericmodels.Anime;
import li.sata.animetoanime.genericmodels.Entry;
import li.sata.animetoanime.repomodels.DailyData;

@SpringBootTest
@ActiveProfiles("dev")
class AnimeToAnimeServiceTests {
	Anime anime1 = new Anime();
	Anime anime2 = new Anime();
	Anime anime3 = new Anime();
	Anime anime4 = new Anime();

	AnimeToAnimeServiceTests(){
		anime1.entryId = 387;
		anime1.name = "Haibane Renmei";

		anime2.entryId = 11809;
		anime2.name = "gdgd Fairies";

		anime3.entryId = 38201;
		anime3.name = "Osomatsu Movie";

		anime4.entryId = 37105;
		anime4.name = "Grand Blue";
	}

	@Autowired
	AnimeToAnimeService service;

	@Autowired
	DailyDataRepository repo;

	@Test
	void longCalculateShortestPathTest() {
		List<Entry> path = service.findShortestPath(anime1, anime2);

		assertFalse(path == null);
		assertFalse(path.size() == 0);

		System.out.println();
		for(Entry e : path) {
			System.out.print(e.name + " -> ");
		}
		System.out.println();
		//System.out.println(JaikanRepository.skippedIds.size() + " cut entries: " + JaikanRepository.skippedIds);
	}

    @Test
    void shortCalculateShortestPathTest() {
        List<Entry> path = service.findShortestPath(anime3, anime4);

        assertFalse(path == null);
        assertFalse(path.size() == 0);

        System.out.println();
        for(Entry e : path) {
            System.out.print(e.name + " -> ");
        }
        System.out.println();
        //System.out.println(JaikanRepository.skippedIds.size() + " cut entries: " + JaikanRepository.skippedIds);
    }

	@Test
	void generateDailyDataTest() {
		service.generateDailyData();

		DailyData generated = repo.findById(DailyData.currentWorkingDate()).orElse(null);

		assertFalse(generated == null);

        for(Entry e : generated.shortestPath) {
            System.out.println(e.name + " -> ");
        }

		System.out.println(generated.anime1.name + " to " + generated.anime2.name + " was generated");
	}
}
