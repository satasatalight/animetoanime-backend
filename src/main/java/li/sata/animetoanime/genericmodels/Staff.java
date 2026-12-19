package li.sata.animetoanime.genericmodels;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

import li.sata.animetoanime.jaikanmodels.JaikanCharacter;
import li.sata.animetoanime.jaikanmodels.JaikanStaff;
import li.sata.animetoanime.jaikanmodels.JaikanVoiceActor;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;

@Entity
public class Staff extends Entry {
    @ElementCollection
    public List<String> positions = new ArrayList<>();

    public Staff() {}

    // for duplicating staff
    public Staff(Staff s) {
        this.name = s.name;
        this.positions.addAll(s.positions);
        this.imageUrl = s.imageUrl;
        this.entryId = s.entryId;
        this.sourceId = s.sourceId;
    }

    // converting from jaikan to base
    public Staff(JaikanStaff jaikanStaff, int sourceId) {
        this.name = jaikanStaff.person.name;
        this.positions = jaikanStaff.positions;
        this.imageUrl = jaikanStaff.person.images.firstDefault();
        this.entryId = jaikanStaff.person.id;
        this.sourceId = sourceId;
    }

    // place initial list of staff into map
    public static void fromJaikanStaffList(List<JaikanStaff> jaikanStaff, HashMap<Integer, Staff> staffMap, int sourceId) {
        for (JaikanStaff staff : jaikanStaff) {
            Staff newStaff = staffMap.getOrDefault(staff.person.id, new Staff(staff, sourceId));

            // check for overlapping voice actor
            if (newStaff instanceof VoiceActor) {
                // add all staff roles on top of VA positions
                for (String position : staff.positions) {
                    newStaff.positions.add(position);
                }
            }

            staffMap.put(staff.person.id, newStaff);
        }
    }

    // extract a full list of voice actors from a character list (one voice actor can voice multiple characters in the same anime)
    public static void fromJaikanCharacterList(List<JaikanCharacter> jaikanCharacters, HashMap<Integer, Staff> staffMap, int sourceId) {
        for(JaikanCharacter jaikanCharacter : jaikanCharacters) {
            fromJaikanCharacter(jaikanCharacter, staffMap, sourceId);
        }
    }

    // merge all VA's from one character into actor map
    static void fromJaikanCharacter(JaikanCharacter jaikanCharacter, HashMap<Integer, Staff> staffMap, int sourceId) {
        for(JaikanVoiceActor jaikanVoiceActor : jaikanCharacter.voiceActors) {
            Staff staff = staffMap.getOrDefault(jaikanVoiceActor.person.id, new VoiceActor(jaikanVoiceActor, sourceId));
            VoiceActor actor;

            // cast up to VA for existing voice actors
            if(staff instanceof VoiceActor) {
                actor = (VoiceActor) staff;
            } 
            
            // convert staff to VA for staff members who also have voice acting roles
            else {
                actor = new VoiceActor(staff);
            }

            actor.positions.add("Voices " + jaikanCharacter.character.name + " in " + jaikanVoiceActor.language);
            actor.characters.add(new Character(jaikanCharacter.character.name, jaikanCharacter.character.images.firstDefault()));
            staffMap.put(jaikanVoiceActor.person.id, actor);
        }
    }
}
