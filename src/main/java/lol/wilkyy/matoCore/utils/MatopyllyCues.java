// Matopylly Design Language 6.0.0: 323 cues and 13 songs, made from vanilla sounds, and the engine that plays them.
// For Paper plugins and Fabric mods. It needs no library. Generated from cues.yml: change the package to your own.
// Send its sounds with MatopyllyCuePlayer (server) or MatopyllyClientCues (client mod).
package lol.wilkyy.matoCore.utils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public final class MatopyllyCues {
    private MatopyllyCues() {}

    /** How big a moment is. A bigger cue cuts off a smaller one. */
    public enum Size { TAP, CUE, STING, FANFARE, SONG }

    /** The instruments that play the parts. A project picks one voice and keeps it, like its accent. */
    public enum Voice {
        /** Glass and piano. Clean, calm, fits anything. */
        CRYSTAL("lead=iron_xylophone*0.44 horn=trumpet*0.37 pad=harp*0.36 low=bass*0.38 top=bell*0.34 kick=basedrum*0.31 snare=snare*0.36 hat=hat*0.35"),
        /** Square waves and synth keys. Fast games and retro looks. */
        ARCADE("lead=bit*1 horn=pling*0.34 pad=pling*0.21 low=bass*0.38 top=bell*0.34 kick=basedrum*0.31 snare=snare*0.36 hat=hat*0.35"),
        /** Trumpets over a deep drone. Tournaments, kingdoms, war. */
        BRASS("lead=trumpet_exposed*0.38 horn=trumpet*0.37 pad=harp*0.36 low=didgeridoo*0.45 top=bell*0.34 kick=basedrum*0.31 snare=snare*0.36 hat=hat*0.35"),
        /** Flute and guitar. Towns, farming, adventure. */
        FOLK("lead=flute*0.43 horn=trumpet_exposed*0.34 pad=guitar*0.44 low=bass*0.38 top=xylophone*0.58 kick=basedrum*0.31 snare=snare*0.36 hat=hat*0.35"),
        /** Banjo and guitar. Western, pirates, comedy. */
        FRONTIER("lead=banjo*0.58 horn=trumpet_weathered*0.46 pad=guitar*0.44 low=bass*0.38 top=xylophone*0.58 kick=basedrum*0.31 snare=snare*0.36 hat=hat*0.35"),
        /** A music box over a drone. Horror, mystery, magic. */
        HAUNTED("lead=chime*0.94 horn=trumpet_weathered*0.46 pad=harp*0.36 low=didgeridoo*0.45 top=bell*0.34 kick=basedrum*0.31 snare=snare*0.36 hat=hat*0.35");

        private final Map<String, String> instruments = new HashMap<>();
        private final Map<String, Float> levels = new HashMap<>();

        Voice(String parts) {
            for (String part : parts.split(" ")) {
                String[] p = part.split("[=*]");
                instruments.put(p[0], p[1]);
                levels.put(p[0], Float.parseFloat(p[2]));
            }
        }
    }

    /** Your project's voice. Pick one and keep it. */
    public static final Voice PROJECT_VOICE = Voice.CRYSTAL;

    /** One sound of a cue. {@code note} is -1 for a sound that has a pitch and no note. */
    public record Note(int tick, String part, int note, float pitch, float volume) {}

    /** A short piece of music. {@code climb} is how far it can rise, {@code length} is where a song starts again. */
    public record Cue(String name, Size size, int climb, boolean urgent, int length, float volume, List<Note> notes) {
        /** Reads the lines of a cue as cues.yml has them, so an owner can change a cue in a config file. */
        public static Cue parse(String name, Size size, int climb, boolean urgent, int length, float volume, List<String> lines) {
            List<Note> notes = new ArrayList<>();
            for (String line : lines) {
                String[] tokens = line.trim().split("\\s+");
                String[] head = tokens[0].split("\\*");
                float level = head.length > 1 ? Float.parseFloat(head[1]) : 1f;
                for (int i = 1; i < tokens.length; i++) {
                    String[] v = tokens[i].split("\\*");
                    String[] p = v[0].split("@");
                    String[] n = p[0].split(":");
                    String[] t = n[0].split("/");
                    float loud = v.length > 1 ? level * Float.parseFloat(v[1]) : level;
                    float pitch = p.length > 1 ? Float.parseFloat(p[1]) : 1f;
                    int first = Integer.parseInt(t[0]);
                    int step = t.length > 1 ? Integer.parseInt(t[1]) : 0;
                    for (int at = first; at == first || step > 0 && at < length; at += step) {
                        if (n.length == 1) notes.add(new Note(at, head[0], -1, pitch, loud));
                        else for (String one : n[1].split("\\+")) notes.add(new Note(at, head[0], Integer.parseInt(one), 1f, loud));
                        if (step == 0) break;
                    }
                }
            }
            notes.sort(Comparator.comparingInt(Note::tick));
            return new Cue(name, size, climb, urgent, length, volume, List.copyOf(notes));
        }

        int rank() {
            return size == Size.FANFARE ? 4 : urgent ? 3 : size.ordinal();
        }
    }

    private static final Map<String, Cue> BY_NAME = new LinkedHashMap<>();
    private static final Map<String, Float> PLAIN = new HashMap<>();
    private static final Map<String, String> MESSAGES = new HashMap<>();
    private static final int[] LADDER = {0, 2, 4, 7, 9, 12, 14, 16, 19, 21, 24};

    static {
        for (String p : "harp=0.51 pling=0.3 bit=0.88 banjo=0.46 guitar=0.62 bass=0.34 didgeridoo=0.4 flute=0.35 cow_bell=0.31 iron_xylophone=0.35 bell=0.69 chime=0.74 xylophone=1 trumpet=0.33 trumpet_exposed=0.31 trumpet_weathered=0.41 trumpet_oxidized=0.59 basedrum=0.31 snare=0.36 hat=0.35".split(" ")) {
            PLAIN.put(p.substring(0, p.indexOf('=')), Float.parseFloat(p.substring(p.indexOf('=') + 1)));
        }
    }

    private static Cue cue(String name, Size size, int climb, boolean urgent, int length, float volume, String... lines) {
        Cue cue = Cue.parse(name, size, climb, urgent, length, volume, List.of(lines));
        BY_NAME.put(name, cue);
        return cue;
    }

    // ---- Interface

    /** A button or a chip was clicked. */
    public static final Cue CLICK = cue("click", Size.TAP, 0, false, 0, 0.72f,
        "hat 0@1.2",
        "pad 0:12");
    /** A Back button. */
    public static final Cue BACK = cue("back", Size.TAP, 0, false, 0, 0.64f,
        "hat 0@0.9",
        "pad 0:7");
    /** The pointer enters a button, in client mods only. */
    public static final Cue HOVER = cue("hover", Size.TAP, 0, false, 0, 1.84f,
        "hat*0.3 0@1.6",
        "top*0.3 0:12");
    /** A menu or a dialog opens. */
    public static final Cue MENU_OPEN = cue("menu-open", Size.TAP, 0, false, 0, 0.51f,
        "ui.toast.in*0.8 0@1.5",
        "pad 0:12 1:16 2:19");
    /** A menu or a dialog closes. */
    public static final Cue MENU_CLOSE = cue("menu-close", Size.TAP, 0, false, 0, 0.5f,
        "ui.toast.out*0.8 0@1.5",
        "pad 0:19 1:16 2:12");
    /** The next page of a menu or a list. */
    public static final Cue PAGE_NEXT = cue("page-next", Size.TAP, 0, false, 0, 0.59f,
        "hat 0@1.2",
        "pad 0:14 1:19");
    /** The previous page. */
    public static final Cue PAGE_BACK = cue("page-back", Size.TAP, 0, false, 0, 0.58f,
        "hat 0@1",
        "pad 0:19 1:14");
    /** Another tab or category. */
    public static final Cue TAB_SWITCH = cue("tab-switch", Size.TAP, 0, false, 0, 0.58f,
        "hat 0@1.1 1@1.4",
        "top 0:12",
        "pad 0:12");
    /** Something is picked in a list. */
    public static final Cue SELECT = cue("select", Size.TAP, 0, false, 0, 0.59f,
        "block.copper_bulb.turn_on*0.25 0@1.4",
        "pad 0:12 1:16");
    /** It is no longer picked. */
    public static final Cue DESELECT = cue("deselect", Size.TAP, 0, false, 0, 0.59f,
        "block.copper_bulb.turn_off*0.25 0@1.4",
        "pad 0:16 1:12");
    /** A setting is turned on. */
    public static final Cue TOGGLE_ON = cue("toggle-on", Size.TAP, 0, false, 0, 0.59f,
        "block.lever.click*0.25 0@1.3",
        "pad 0:12 2:19");
    /** A setting is turned off. */
    public static final Cue TOGGLE_OFF = cue("toggle-off", Size.TAP, 0, false, 0, 0.58f,
        "block.lever.click*0.25 0@0.9",
        "pad 0:19 2:12");
    /** A slider or a counter moves one step. Higher values sound higher. */
    public static final Cue SLIDER = cue("slider", Size.TAP, 10, false, 0, 0.59f,
        "hat*0.6 0@1.3",
        "pad 0:0");
    /** A list is sorted or filtered. */
    public static final Cue SORT = cue("sort", Size.TAP, 0, false, 0, 0.55f,
        "hat 0 1 2",
        "top 0:12 1:14 2:16");
    /** A search box opens. */
    public static final Cue SEARCH = cue("search", Size.TAP, 0, false, 0, 0.51f,
        "hat 0@1.3",
        "pad 0:7 2:14");
    /** Typed text is sent in. */
    public static final Cue SUBMIT = cue("submit", Size.TAP, 0, false, 0, 0.41f,
        "hat 0@1.1",
        "pad 0:12 2:12+19");
    /** Text went to the clipboard. */
    public static final Cue COPIED = cue("copied", Size.TAP, 0, false, 0, 0.73f,
        "hat 0@1.4 1@1.6",
        "top 0:16 1:24");
    /** A question before something that can't be undone. It ends high and open. */
    public static final Cue ASK = cue("ask", Size.CUE, 0, false, 0, 0.48f,
        "lead 0:16 3:21",
        "low 0:9");
    /** Yes to that question. It answers and lands home. */
    public static final Cue CONFIRM = cue("confirm", Size.CUE, 0, false, 0, 0.44f,
        "lead 0:21 2:24",
        "pad 2:12+16",
        "low 2:0");
    /** No to that question. */
    public static final Cue CANCEL = cue("cancel", Size.CUE, 0, false, 0, 0.48f,
        "lead 0:21 2:16",
        "low 2:9");
    /** A button that can't be used now. */
    public static final Cue LOCKED = cue("locked", Size.TAP, 0, false, 0, 0.31f,
        "block.chest.locked*0.35 0@1.3",
        "low 0:9 2:9");

    // ---- Status

    /** ✔ It worked. */
    public static final Cue SUCCESS = cue("success", Size.CUE, 0, false, 0, 0.72f,
        "lead 0:19 3:24",
        "pad 3:12+16",
        "top 3:12");
    /** ✔ Saved, set or changed: small routine work. */
    public static final Cue SAVED = cue("saved", Size.CUE, 0, false, 0, 0.95f,
        "hat 0@1.2 3@1.2",
        "pad 0:12+19 3:16+24");
    /** ✔ A long job is done: an import, a backup, a big paste. */
    public static final Cue FINISHED = cue("finished", Size.CUE, 0, false, 0, 0.66f,
        "pad 0:7 2:12 4:16",
        "lead 7:19 10:24",
        "top 10:12",
        "low 10:0");
    /** ℹ Something to know. */
    public static final Cue INFO = cue("info", Size.CUE, 0, false, 0, 1.06f,
        "top 0:12 3:12",
        "pad 0:12+19");
    /** A hint or a tip. */
    public static final Cue TIP = cue("tip", Size.CUE, 0, false, 0, 1.17f,
        "top 0:19 2:16 4:21",
        "pad 0:12");
    /** ⚠ Act soon. The bass slides onto the danger note. */
    public static final Cue WARNING = cue("warning", Size.CUE, 0, true, 0, 0.61f,
        "lead 0:14 4:14",
        "low 0:7 4:6",
        "hat 0 4");
    /** ✘ It failed. */
    public static final Cue ERROR = cue("error", Size.CUE, 0, false, 0, 0.7f,
        "low 0:16 3:9",
        "pad 0:16 3:9",
        "kick 3");
    /** ✘ You may not do this. */
    public static final Cue DENIED = cue("denied", Size.CUE, 0, false, 0, 0.59f,
        "low 0:9 2:9",
        "pad 0:9+18 2:9+18");
    /** ⌛ Too early: a cooldown is running. */
    public static final Cue NOT_YET = cue("not-yet", Size.TAP, 0, false, 0, 0.43f,
        "hat 0@0.8 2@0.8",
        "low 0:4 2:4");
    /** ℹ Nothing changed, nothing found. */
    public static final Cue NOTHING = cue("nothing", Size.CUE, 0, false, 0, 1.39f,
        "hat 0@0.9",
        "pad 0:12 3:12");
    /** Something was undone. Success, played backward. */
    public static final Cue UNDONE = cue("undone", Size.CUE, 0, false, 0, 0.67f,
        "lead 0:24 2:19 4:12",
        "ui.toast.out*0.6 0@1.2");
    /** Something was deleted. */
    public static final Cue DELETED = cue("deleted", Size.CUE, 0, false, 0, 1f,
        "block.composter.empty*0.3 0@1.2",
        "pad 0:19 2:12 4:7");

    // ---- People

    /** A private message arrives. */
    public static final Cue MESSAGE = cue("message", Size.CUE, 0, false, 0, 1.11f,
        "top 0:12 2:19",
        "pad 2:12+19");
    /** Your message went out. */
    public static final Cue MESSAGE_SENT = cue("message-sent", Size.TAP, 0, false, 0, 0.47f,
        "entity.arrow.shoot*0.12 0@1.8",
        "pad 0:12 1:19");
    /** Your name in chat. */
    public static final Cue MENTION = cue("mention", Size.CUE, 0, false, 0, 1.02f,
        "top 0:19 2:24 5:19 7:24",
        "pad 0:12 5:12");
    /** A line in a quiet channel: party, guild or staff chat. */
    public static final Cue CHANNEL = cue("channel", Size.TAP, 0, false, 0, 0.64f,
        "hat*0.5 0@1.3",
        "pad 0:14");
    /** New mail. */
    public static final Cue MAIL = cue("mail", Size.CUE, 0, false, 0, 1.17f,
        "hat 0@1.2",
        "top 0:12 3:16 6:19",
        "pad 6:12");
    /** A friend comes online. */
    public static final Cue FRIEND_JOIN = cue("friend-join", Size.CUE, 0, false, 0, 0.57f,
        "lead 0:7 2:12 4:16",
        "pad 4:12");
    /** A friend goes offline. */
    public static final Cue FRIEND_LEAVE = cue("friend-leave", Size.CUE, 0, false, 0, 0.3f,
        "lead 0:16 2:12 4:7",
        "pad 4:0");
    /** Someone asks you something: a trade, a duel, a party. It ends on a question. */
    public static final Cue REQUEST = cue("request", Size.CUE, 0, false, 0, 0.59f,
        "pad 0:9",
        "lead 0:12 3:16 6:21",
        "top 6:9");
    /** Your request went out. */
    public static final Cue REQUEST_SENT = cue("request-sent", Size.CUE, 0, false, 0, 0.72f,
        "entity.arrow.shoot*0.12 0@1.6",
        "pad 0:12 2:16");
    /** They said yes. It answers the question. */
    public static final Cue REQUEST_ACCEPTED = cue("request-accepted", Size.CUE, 0, false, 0, 0.63f,
        "lead 0:21 2:19 5:24",
        "pad 5:12+16",
        "top 5:12");
    /** They said no. */
    public static final Cue REQUEST_DECLINED = cue("request-declined", Size.CUE, 0, false, 0, 0.56f,
        "lead 0:21 3:16 6:9",
        "low 6:9");
    /** Nobody answered. The question fades. */
    public static final Cue REQUEST_EXPIRED = cue("request-expired", Size.CUE, 0, false, 0, 0.92f,
        "hat 0 4*0.6 8*0.3",
        "pad 0:21 4:21*0.6 8:21*0.3");
    /** Someone joins your party, guild or island. */
    public static final Cue PARTY_JOIN = cue("party-join", Size.CUE, 0, false, 0, 0.48f,
        "kick 0 4",
        "lead 0:12 2:16 4:19",
        "pad 4:12+16");
    /** Someone leaves it. */
    public static final Cue PARTY_LEAVE = cue("party-leave", Size.CUE, 0, false, 0, 0.54f,
        "kick 0",
        "lead 0:19 2:16 4:12",
        "pad 4:7");
    /** You lead now. */
    public static final Cue PARTY_LEADER = cue("party-leader", Size.CUE, 0, false, 0, 0.63f,
        "snare 0 2",
        "lead 0:19 2:19 4:24",
        "horn*0.5 4:12+19");
    /** The group is gone. */
    public static final Cue PARTY_DISBANDED = cue("party-disbanded", Size.CUE, 0, false, 0, 0.53f,
        "lead 0:19 3:16 6:12 9:9",
        "low 9:9");
    /** A message for the whole server, like a station chime. */
    public static final Cue ANNOUNCEMENT = cue("announcement", Size.STING, 0, false, 0, 0.7f,
        "lead 0:12 5:19 10:16 15:24",
        "pad 0:0+7 5:7+12 10:12+19 15:12+16",
        "top 10:16 15:24",
        "low 0:0 15:0");
    /** A character says a line. Give each character its own step, so each has a voice. */
    public static final Cue NPC_TALK = cue("npc-talk", Size.TAP, 4, false, 0, 0.42f,
        "pad 0:12 2:14 3:12",
        "hat*0.3 0@1.5");
    /** The player has to answer. */
    public static final Cue NPC_CHOICE = cue("npc-choice", Size.CUE, 0, false, 0, 1.13f,
        "hat 0@1.2",
        "pad 0:12+16",
        "top 3:21");
    /** The talk is over. */
    public static final Cue NPC_DONE = cue("npc-done", Size.CUE, 0, false, 0, 1.29f,
        "pad 0:16 3:12",
        "top 3:12*0.5");
    /** A present for you. */
    public static final Cue GIFT = cue("gift", Size.STING, 0, false, 0, 0.7f,
        "lead 0:12 2:16 4:19 6:21 8:24 12:21 14:24",
        "pad 0:12 4:16 8:12+16 12:9+17 14:12+16+19",
        "hat 0 4 8 12",
        "top 8:12 10:19 16:19 18:24",
        "entity.firework_rocket.twinkle*0.12 14@1.2");
    /** The crowd is happy. */
    public static final Cue CHEER = cue("cheer", Size.STING, 0, false, 0, 0.46f,
        "entity.villager.celebrate*0.5 0@1 2@1.25 5@0.9",
        "hat 0 2 3 5 6 8 9 11",
        "kick 0 4 8 12",
        "lead 0:12 2:16 4:19 8:24 10:21 12:24",
        "pad 8:12+16 12:12+16+19");
    /** The crowd feels sorry, with a tired old horn. */
    public static final Cue AWW = cue("aww", Size.STING, 0, false, 0, 0.71f,
        "entity.villager.no*0.35 0@0.85 6@0.95",
        "trumpet_oxidized 0:14 6:12 12:11 18:9",
        "pad 0:7+11 6:9+12 12:7+11 18:9+12",
        "low 0:7 18:9");

    // ---- Lobby

    /** Joining the server. The Matopylly signature: home, fifth, home. */
    public static final Cue WELCOME = cue("welcome", Size.STING, 0, false, 0, 0.66f,
        "low 0:0 12:5 18:0",
        "lead 0:12 3:19 6:24 12:21 15:19 18:24",
        "pad 0:12+16 6:12+16+19 12:9+17 18:12+16+19",
        "top 20:12 22:19 24:24");
    /** The very first visit. The signature grows into a song. */
    public static final Cue FIRST_JOIN = cue("first-join", Size.FANFARE, 0, false, 0, 0.69f,
        "lead 0:12 3:19 6:24 12:21 15:19 18:17 21:19 24:16 30:12 33:19 36:24 42:21 45:23 48:24",
        "low 0:0 12:5 18:7 24:9 30:0 36:5 42:7 48:0",
        "pad 0:12+16 6:12+19 12:9+12+17 18:7+11+14 24:9+12+16 30:12+16 36:9+12+17 42:11+14+19 48:12+16+19",
        "horn*0.5 36:12+17 42:14+19 48:12+19",
        "kick 0 24 36 48",
        "snare 42 44 46",
        "top 50:12 52:16 54:19 56:24");
    /** You are in the queue. */
    public static final Cue QUEUE_JOIN = cue("queue-join", Size.CUE, 0, false, 0, 0.6f,
        "hat 0 2 4",
        "lead 0:12 2:14 4:19");
    /** You left the queue. */
    public static final Cue QUEUE_LEAVE = cue("queue-leave", Size.CUE, 0, false, 0, 0.6f,
        "hat 0 2 4",
        "lead 0:19 2:14 4:12");
    /** Another player joins the lobby. The fuller it is, the higher it gets. */
    public static final Cue LOBBY_FILL = cue("lobby-fill", Size.TAP, 7, false, 0, 0.62f,
        "hat 0@1.2",
        "pad 0:0 2:7");
    /** A player leaves the lobby. */
    public static final Cue LOBBY_DROP = cue("lobby-drop", Size.TAP, 7, false, 0, 0.35f,
        "hat 0@0.9",
        "pad 0:7 2:0");
    /** A match is ready for you. */
    public static final Cue MATCH_FOUND = cue("match-found", Size.STING, 0, true, 0, 0.55f,
        "snare 0 2 4 10 11 12",
        "lead 0:12 2:12 4:12 7:19 10:16 13:24",
        "horn*0.7 7:12+19 13:12+16+19",
        "pad 7:12+16 13:12+16+19",
        "low 0:0 7:0 10:7 13:0",
        "kick 7 13",
        "top 15:12 17:19 19:24");
    /** You are ready. */
    public static final Cue READY = cue("ready", Size.CUE, 0, false, 0, 0.57f,
        "kick 0",
        "low 0:0",
        "lead 0:16 2:19");
    /** You are not ready after all. */
    public static final Cue UNREADY = cue("unready", Size.CUE, 0, false, 0, 0.57f,
        "kick 0",
        "low 0:0",
        "lead 0:19 2:16");
    /** Your vote counts. */
    public static final Cue VOTE = cue("vote", Size.TAP, 0, false, 0, 0.77f,
        "hat 0@1.1",
        "top 0:12 2:16",
        "pad 2:12");
    /** The vote is over and a map is chosen. */
    public static final Cue VOTE_DONE = cue("vote-done", Size.STING, 0, false, 0, 0.54f,
        "lead 0:12 2:14 4:16 6:17 8:19 12:24",
        "pad 0:7 4:12 8:7+11+14 12:12+16+19",
        "snare 8 9 10 11",
        "kick 12",
        "low 8:7 12:0",
        "top 12:12 14:24");
    /** A kit, class or character is chosen. */
    public static final Cue KIT_PICKED = cue("kit-picked", Size.CUE, 0, false, 0, 0.64f,
        "item.armor.equip_iron*0.45 0@1.1",
        "lead 0:9 2:16",
        "pad 2:12");
    /** You are on a team. */
    public static final Cue TEAM_JOINED = cue("team-joined", Size.CUE, 0, false, 0, 0.38f,
        "kick 0 3",
        "snare 3",
        "lead 0:12+19 3:16+24",
        "low 0:0 3:0");
    /** A secret role is about to show. */
    public static final Cue ROLE_REVEAL = cue("role-reveal", Size.STING, 0, false, 0, 1.09f,
        "low 0:9 8:9 16:6",
        "pad 0:9 4:12 8:16 12:21 16:18+24",
        "kick*0.6 0 8 16",
        "hat*0.6 4 12");
    /** You are one of the good ones. */
    public static final Cue ROLE_GOOD = cue("role-good", Size.STING, 0, false, 0, 0.59f,
        "lead 0:12 3:19 6:24 10:21 13:24",
        "pad 0:12 6:12+16 10:9+17 13:12+16+19",
        "low 0:0 6:0 10:5 13:0",
        "top 8:19 15:19 17:24");
    /** You are the traitor. */
    public static final Cue ROLE_BAD = cue("role-bad", Size.STING, 0, false, 0, 0.68f,
        "lead 0:21 3:18 6:21 9:18 12:9",
        "low 0:9 6:6 12:9",
        "didgeridoo*0.6 0:9 12:9",
        "pad 12:9+12+16",
        "kick 12",
        "hat 0 3 6 9");
    /** What the round is about. */
    public static final Cue BRIEFING = cue("briefing", Size.CUE, 0, false, 0, 0.55f,
        "snare 0 3",
        "lead 0:12 3:12 6:16",
        "pad 6:12");

    // ---- Match

    /** 60, 30 or 10 seconds are left before the start. */
    public static final Cue TIME_MARK = cue("time-mark", Size.CUE, 0, false, 0, 0.6f,
        "hat 0 4",
        "lead 0:19 4:19",
        "pad 0:7+12 4:7+12");
    /** Five. The countdown is one tune, a note a second, that lands on go. */
    public static final Cue COUNT_5 = cue("count-5", Size.CUE, 0, false, 0, 0.61f,
        "hat 0 10*0.5",
        "lead 0:7",
        "low 0:7",
        "pad 0:12");
    /** Four. */
    public static final Cue COUNT_4 = cue("count-4", Size.CUE, 0, false, 0, 0.65f,
        "hat 0 10*0.5",
        "lead 0:9",
        "low 0:7",
        "pad 0:12");
    /** Three. The number turns orange, the drums come in. */
    public static final Cue COUNT_3 = cue("count-3", Size.CUE, 0, false, 0, 0.62f,
        "kick 0",
        "hat 0 5*0.5 10*0.7 15*0.5",
        "lead 0:12",
        "low 0:7",
        "pad 0:7");
    /** Two. */
    public static final Cue COUNT_2 = cue("count-2", Size.CUE, 0, false, 0, 0.64f,
        "kick 0 10",
        "hat 0 5*0.5 10*0.7 15*0.5",
        "lead 0:14",
        "low 0:7",
        "pad 0:7");
    /** One, with a drum roll into go. */
    public static final Cue COUNT_1 = cue("count-1", Size.CUE, 0, false, 0, 0.63f,
        "kick 0",
        "snare 10*0.4 12*0.5 14*0.6 16*0.8 18",
        "lead 0:19",
        "low 0:7",
        "pad 0:7+14");
    /** Go. */
    public static final Cue GO = cue("go", Size.STING, 0, true, 0, 0.57f,
        "kick 0 3 6",
        "snare 4 5",
        "low 0:0 6:0",
        "horn*0.7 0:12+19 6:12+19",
        "lead 0:24 3:19 6:24",
        "pad 0:12+16 6:12+16+19",
        "top 6:12 8:16 10:19 12:24");
    /** A new round begins. */
    public static final Cue ROUND_START = cue("round-start", Size.STING, 0, false, 0, 0.53f,
        "snare 0 2 3 5 6",
        "kick 0 6 12",
        "horn*0.7 0:12 3:12 6:19 9:16 12:12+19",
        "lead 6:19 9:16 12:24",
        "pad 6:12+16 12:12+16+19",
        "low 0:0 6:7 12:0");
    /** You won the round. */
    public static final Cue ROUND_WON = cue("round-won", Size.STING, 0, false, 0, 0.45f,
        "kick 0 4 10 14",
        "snare 2 8 12 13",
        "lead 0:19 2:19 4:24 8:19 10:21 12:23 14:24",
        "pad 4:12+16+19 8:12+16 10:9+17 12:11+14 14:12+16+19",
        "horn*0.5 4:12+19 14:12+16+19",
        "low 0:7 4:0 10:5 12:7 14:0",
        "top 16:19 18:24");
    /** You lost the round. */
    public static final Cue ROUND_LOST = cue("round-lost", Size.STING, 0, false, 0, 0.77f,
        "lead 0:19 4:16 8:14 12:12 16:9",
        "pad 0:12 8:7+11 16:9+12+16",
        "low 0:4 8:7 16:9",
        "kick 16");
    /** Nobody won the round. */
    public static final Cue ROUND_DRAWN = cue("round-drawn", Size.STING, 0, false, 0, 0.79f,
        "lead 0:12 4:14 8:12 12:14",
        "pad 0:7 12:7+19",
        "low 0:0 12:7");
    /** Halfway, or a change of sides. */
    public static final Cue HALF_TIME = cue("half-time", Size.STING, 0, false, 0, 0.61f,
        "block.bell.use*0.25 0@0.97",
        "lead 0:19 5:16 10:12 15:19",
        "pad 0:12+16 10:4+7 15:7+14",
        "low 0:0 10:0 15:7");
    /** The next point decides it. It stops one step before home. */
    public static final Cue MATCH_POINT = cue("match-point", Size.STING, 0, false, 0, 0.57f,
        "kick 0 4 8 12",
        "snare 10 11",
        "hat 0 2 4 6 8 10 12",
        "low 0:0 4:0 8:5 12:7",
        "lead 0:16 4:19 8:21 12:23",
        "pad 0:7+12 8:9+12 12:11+14");
    /** One minute left. */
    public static final Cue FINAL_MINUTE = cue("final-minute", Size.STING, 0, true, 0, 0.69f,
        "hat 0 2 4 6 8 10 12 14",
        "low 0:9 4:9 8:9 12:6 16:9",
        "lead 0:21 4:21 8:21 12:18 16:21",
        "pad 0:9+12 8:9+12 12:6+12 16:9+12+16",
        "kick 0 4 8 12 16");
    /** A second passes, in the last ten. */
    public static final Cue CLOCK_TICK = cue("clock-tick", Size.TAP, 0, false, 0, 0.95f,
        "hat 0@1.5",
        "cow_bell*0.35 0:12");
    /** The next second. Take turns with clock-tick. */
    public static final Cue CLOCK_TOCK = cue("clock-tock", Size.TAP, 0, false, 0, 0.84f,
        "hat 0@1.1",
        "cow_bell*0.35 0:7");
    /** More time to break a tie. */
    public static final Cue OVERTIME = cue("overtime", Size.STING, 0, true, 0, 0.91f,
        "snare 0 3 6 9",
        "horn*0.7 0:9 3:9 6:9 9:16",
        "low 0:9 9:9",
        "lead 9:21 12:18 15:21",
        "kick 0 9");
    /** One life left for everyone. */
    public static final Cue SUDDEN_DEATH = cue("sudden-death", Size.STING, 0, true, 0, 0.8f,
        "entity.wither.ambient*0.15 0@0.7",
        "kick 0 6 12 18",
        "low 0:9 6:6 12:9 18:6",
        "lead 0:21 6:18 12:21 18:18");
    /** The clock ran out. */
    public static final Cue TIME_UP = cue("time-up", Size.STING, 0, true, 0, 0.68f,
        "block.bell.use*0.35 0@0.97 5@0.97 10@0.97",
        "lead 0:19 5:19 10:19 15:12",
        "pad 15:7+12+16",
        "low 0:7 10:7 15:0",
        "kick 15");
    /** You won the match. */
    public static final Cue WIN = cue("win", Size.FANFARE, 0, true, 0, 0.56f,
        "lead 0:12 2:12 4:12 6:19 12:16 15:19 18:24 24:21 26:21 28:21 30:24 33:21 36:19 39:21 42:23 45:19 48:24 54:19 56:21 58:23 60:24",
        "horn*0.6 0:12 2:12 4:12 6:12+19 18:12+16+19 24:9+17 26:9+17 28:9+17 30:12+21 36:11+19 42:14+19 48:12+16+19 54:14 56:14 58:14 60:12+16+19",
        "pad 6:12+16 12:12+16 18:12+16+19 24:9+12+17 30:9+12+17 36:11+14+19 42:11+14+19 48:12+16+19 54:11+14 60:12+16+19",
        "low 0:0 6:0 12:0 15:7 18:0 24:5 30:5 36:7 42:7 48:0 54:7 60:0",
        "kick 0 6 12 18 24 30 36 42 48 60",
        "snare 2 4 15 26 28 33 39 45 54 56 57 58 59",
        "top 62:12 64:16 66:19 68:24",
        "entity.firework_rocket.blast*0.12 48@1 60@1.2",
        "entity.firework_rocket.twinkle*0.12 66@1.2");
    /** You lost the match. Sad, not mocking. */
    public static final Cue LOSE = cue("lose", Size.FANFARE, 0, true, 0, 0.83f,
        "lead 0:21 6:19 12:16 18:17 24:16 30:14 36:16 42:12 48:9",
        "pad 0:9+12+16 12:9+12 18:5+9+12 30:7+11+14 36:7+11 48:9+12+16",
        "low 0:9 12:9 18:5 30:7 36:4 48:9",
        "trumpet_oxidized*0.25 48:9",
        "kick*0.6 0 18 36 48",
        "top 50:16*0.5 53:12*0.4 56:9*0.3");
    /** The match is a tie. It ends on an open chord. */
    public static final Cue DRAW = cue("draw", Size.STING, 0, true, 0, 0.78f,
        "lead 0:12 4:16 8:19 14:14+19",
        "pad 0:7 8:12 14:2+7",
        "low 0:0 8:0 14:7",
        "kick 0 14");
    /** The best player of the match. */
    public static final Cue MVP = cue("mvp", Size.FANFARE, 0, false, 0, 0.51f,
        "snare 0*0.4 2*0.4 4*0.5 6*0.6 8*0.7 9*0.7 10*0.8 11*0.9 34 35",
        "kick 12 18 24 30 36",
        "horn*0.8 12:12+19 15:12 18:16 21:19 24:12+16+19 30:9+17 33:11+14 36:12+16+19",
        "lead 12:19 15:16 18:19 21:21 24:24 30:21 33:23 36:24",
        "pad 12:12+16 18:12+16 24:12+16+19 30:5+9+12 33:7+11+14 36:12+16+19",
        "low 12:0 18:4 24:0 30:5 33:7 36:0",
        "entity.villager.celebrate*0.4 36@1 39@1.25",
        "top 38:12 40:16 42:19 44:24");
    /** The start is called off. */
    public static final Cue CANCELLED = cue("cancelled", Size.CUE, 0, false, 0, 0.54f,
        "hat 0",
        "lead 0:19 3:12 6:7",
        "low 6:7");
    /** You are watching now. The colors fade. */
    public static final Cue SPECTATE = cue("spectate", Size.CUE, 0, false, 0, 0.59f,
        "pad 0:16 4:12 8:7 12:0",
        "top 0:16*0.4 8:7*0.3");
    /** You are back in a running match. */
    public static final Cue REJOINED = cue("rejoined", Size.CUE, 0, false, 0, 0.52f,
        "snare 0 2",
        "lead 0:12 2:12 4:19",
        "pad 4:12");
    /** Someone else is out, for everyone to hear. */
    public static final Cue PLAYER_OUT = cue("player-out", Size.CUE, 0, false, 0, 0.36f,
        "block.bell.use*0.3 0@0.77",
        "low 0:9",
        "pad 0:9+16 4:9");
    /** Only two are left. */
    public static final Cue FINAL_TWO = cue("final-two", Size.STING, 0, false, 0, 0.72f,
        "kick 0 4 8 12",
        "low 0:9 8:9",
        "lead 0:9 4:12 8:16 12:21",
        "pad 12:9+12");

    // ---- Combat

    /** Your hit landed. */
    public static final Cue HIT = cue("hit", Size.TAP, 0, false, 0, 0.88f,
        "hat 0@1.4",
        "top 0:12",
        "pad 0:12");
    /** A critical hit. */
    public static final Cue CRIT = cue("crit", Size.TAP, 0, false, 0, 0.64f,
        "entity.player.attack.crit*0.25 0@1.2",
        "top 0:19 1:24",
        "pad 1:12");
    /** A hit on the head, or another perfect hit. */
    public static final Cue HEADSHOT = cue("headshot", Size.TAP, 0, false, 0, 0.58f,
        "snare 0@1.6",
        "top 0:24 1:24 2:24",
        "pad 0:12+19");
    /** Your hit was blocked. */
    public static final Cue HIT_BLOCKED = cue("hit-blocked", Size.TAP, 0, false, 0, 0.53f,
        "item.shield.block*0.25 0@1.3",
        "pad 0:9");
    /** The target can't be hurt. */
    public static final Cue HIT_IMMUNE = cue("hit-immune", Size.TAP, 0, false, 0, 0.64f,
        "cow_bell*0.4 0:9",
        "low 0:9");
    /** You missed. */
    public static final Cue HIT_MISSED = cue("hit-missed", Size.TAP, 0, false, 0, 1.45f,
        "entity.player.attack.nodamage*0.35 0@1.4",
        "hat 0@0.8");
    /** You blocked at the right moment. */
    public static final Cue PARRY = cue("parry", Size.CUE, 0, false, 0, 0.69f,
        "item.shield.block*0.3 0@1.6",
        "cow_bell*0.5 0:19 2:24",
        "lead 2:24");
    /** You took someone out. Go up one step for each kill in a row. */
    public static final Cue KILL = cue("kill", Size.CUE, 5, false, 0, 0.51f,
        "kick 0",
        "low 0:0",
        "lead 0:7 2:12",
        "top 2:12");
    /** You helped with a kill. */
    public static final Cue ASSIST = cue("assist", Size.CUE, 0, false, 0, 1.18f,
        "pad 0:12 2:16",
        "top 2:16");
    /** Two in a row. */
    public static final Cue DOUBLE_KILL = cue("double-kill", Size.CUE, 0, false, 0, 0.45f,
        "kick 0 2",
        "low 0:0",
        "lead 0:12 2:16 4:16",
        "pad 4:12",
        "top 4:16");
    /** Three in a row. Each one adds a note. */
    public static final Cue TRIPLE_KILL = cue("triple-kill", Size.CUE, 0, false, 0, 0.39f,
        "kick 0 4",
        "snare 2",
        "low 0:0 4:0",
        "lead 0:12 2:16 4:19",
        "pad 4:12+16",
        "top 4:19");
    /** Four in a row. */
    public static final Cue QUAD_KILL = cue("quad-kill", Size.CUE, 0, false, 0, 0.35f,
        "kick 0 4 6",
        "snare 2",
        "low 0:0 6:9",
        "lead 0:12 2:16 4:19 6:21",
        "pad 4:12+16 6:9+12",
        "horn*0.5 6:9+16",
        "top 6:21");
    /** Five in a row. The tune comes home. */
    public static final Cue PENTA_KILL = cue("penta-kill", Size.STING, 0, true, 0, 0.58f,
        "kick 0 4 8 14",
        "snare 2 6 12",
        "low 0:0 8:0 14:0",
        "lead 0:12 2:16 4:19 6:21 8:24 12:21 14:24",
        "pad 8:12+16+19 14:12+16+19",
        "horn*0.7 8:12+19 12:9 14:12+19",
        "top 10:19 14:12 16:19 18:24");
    /** The first kill of the match. */
    public static final Cue FIRST_BLOOD = cue("first-blood", Size.STING, 0, false, 0, 0.59f,
        "snare 0 2 8",
        "kick 5 10",
        "horn*0.7 0:9 2:9 5:16 10:9+16",
        "lead 5:21 8:19 10:21",
        "low 0:9 5:9 10:9",
        "pad 10:9+12+16");
    /** Someone is on a streak, for everyone. */
    public static final Cue STREAK = cue("streak", Size.STING, 0, false, 0, 0.5f,
        "snare 0 1 2 4 10",
        "kick 0 4 7 12",
        "horn*0.6 0:12 2:12 4:16 7:19 12:12+19",
        "lead 4:19 7:24 10:21 12:24",
        "low 0:0 7:0 10:5 12:0",
        "pad 7:12+16 10:9+17 12:12+16+19");
    /** You stopped someone's streak. */
    public static final Cue STREAK_ENDED = cue("streak-ended", Size.STING, 0, false, 0, 0.59f,
        "snare 0 8",
        "kick 4 8",
        "lead 0:21 2:19 4:16 6:19 8:24",
        "low 0:9 8:0",
        "pad 0:9+12 8:12+16",
        "top 10:12 12:24");
    /** You got back at the one who got you. From dark to home. */
    public static final Cue REVENGE = cue("revenge", Size.STING, 0, false, 0, 0.54f,
        "kick 0 4 10",
        "low 0:9 4:4 10:0",
        "lead 0:9 2:9 4:16 7:19 10:24",
        "pad 4:9 10:12+16");
    /** You died and will be back. */
    public static final Cue DEATH = cue("death", Size.CUE, 0, true, 0, 0.68f,
        "kick 0",
        "lead 0:16 4:12 8:9",
        "low 8:9",
        "didgeridoo*0.5 8:9");
    /** You are out for good. */
    public static final Cue ELIMINATED = cue("eliminated", Size.STING, 0, true, 0, 0.81f,
        "block.bell.use*0.25 0@0.77",
        "lead 0:21 5:16 10:12 15:9",
        "pad 0:9+12 15:9+12+16",
        "low 0:9 15:9",
        "didgeridoo*0.5 15:9");
    /** A shield is gone. */
    public static final Cue SHIELD_BREAK = cue("shield-break", Size.CUE, 0, true, 0, 0.59f,
        "item.shield.break*0.35 0@1",
        "lead 0:21 2:16 4:9",
        "low 4:9");
    /** Heartbeat. Play it once a second while health is low. */
    public static final Cue LOW_HEALTH = cue("low-health", Size.TAP, 0, false, 0, 0.5f,
        "kick 0 3*0.6",
        "low 0:9 3:6*0.7");
    /** You healed. */
    public static final Cue HEAL = cue("heal", Size.CUE, 0, false, 0, 1.09f,
        "pad 0:12 2:16 4:19",
        "top 4:12*0.5");
    /** You are at full health. */
    public static final Cue FULL_HEALTH = cue("full-health", Size.CUE, 0, false, 0, 0.83f,
        "pad 0:12 2:16 4:19",
        "lead 6:24",
        "top 6:12");
    /** You are down and can be revived. */
    public static final Cue DOWNED = cue("downed", Size.CUE, 0, true, 0, 0.53f,
        "kick 0 6",
        "lead 0:16 3:14 6:9",
        "low 0:4 6:9");
    /** A teammate is down. */
    public static final Cue ALLY_DOWN = cue("ally-down", Size.CUE, 0, true, 0, 0.62f,
        "kick 0 6",
        "lead 0:21 3:16 6:21 9:16",
        "low 0:9 6:9");
    /** Reviving someone. One step for every tenth. */
    public static final Cue REVIVING = cue("reviving", Size.TAP, 10, false, 0, 0.54f,
        "hat*0.6 0@1.2",
        "pad 0:0",
        "low 0:0");
    /** Back on your feet. */
    public static final Cue REVIVED = cue("revived", Size.CUE, 0, false, 0, 0.51f,
        "low 0:9 9:0",
        "lead 0:9 3:12 6:19 9:24",
        "pad 9:12+16",
        "top 9:12");
    /** A second until you respawn. */
    public static final Cue RESPAWN_COUNT = cue("respawn-count", Size.TAP, 5, false, 0, 0.91f,
        "hat 0@1.1",
        "pad 0:7");
    /** You are back. */
    public static final Cue RESPAWNED = cue("respawned", Size.CUE, 0, false, 0, 0.69f,
        "block.respawn_anchor.charge*0.1 0@1.5",
        "pad 0:0 2:7 4:12 6:19",
        "lead 6:24");
    /** Spawn protection is over. */
    public static final Cue EXPOSED = cue("exposed", Size.CUE, 0, false, 0, 0.8f,
        "hat 0 2",
        "pad 0:16 2:9",
        "low 2:9");
    /** You are in combat. */
    public static final Cue COMBAT_ON = cue("combat-on", Size.CUE, 0, true, 0, 0.76f,
        "snare 0 3",
        "low 0:9 3:9",
        "pad 0:9+16");
    /** Combat is over. */
    public static final Cue COMBAT_OFF = cue("combat-off", Size.CUE, 0, false, 0, 0.85f,
        "pad 0:9 3:12",
        "lead 3:19");
    /** You are the last of your team. */
    public static final Cue LAST_ALIVE = cue("last-alive", Size.STING, 0, true, 0, 0.79f,
        "kick 0 5 10 15",
        "snare 12 13 14",
        "low 0:9 5:9 10:9 15:9",
        "lead 0:9 5:12 10:16 15:21",
        "pad 15:9+12+16");
    /** Another team is out. */
    public static final Cue TEAM_OUT = cue("team-out", Size.CUE, 0, false, 0, 0.29f,
        "block.bell.use*0.3 0@0.87",
        "lead 0:12 3:16 6:19",
        "horn*0.5 6:12",
        "low 0:0");
    /** Someone dangerous is close. Play it more often as they get closer. */
    public static final Cue HUNTER_NEAR = cue("hunter-near", Size.TAP, 0, false, 0, 0.44f,
        "kick 0 4*0.7",
        "low 0:9 4:6");
    /** You were seen. */
    public static final Cue SPOTTED = cue("spotted", Size.CUE, 0, true, 0, 0.69f,
        "snare 0",
        "lead 0:18+24 2:18+24",
        "top 0:18 2:24");

    // ---- Objectives

    /** A point fills. One step for every tenth. */
    public static final Cue CAPTURE_STEP = cue("capture-step", Size.TAP, 10, false, 0, 0.35f,
        "kick*0.5 0",
        "pad 0:0",
        "low*0.6 0:0");
    /** Your team took the point. */
    public static final Cue CAPTURED = cue("captured", Size.STING, 0, false, 0, 0.49f,
        "kick 0 8 14",
        "snare 4 6 11",
        "low 0:0 8:0 11:5 14:0",
        "lead 0:12 2:16 4:19 8:24 11:21 14:24",
        "horn*0.6 8:12+19 14:12+19",
        "pad 8:12+16 11:9+17 14:12+16+19");
    /** Your team lost the point. */
    public static final Cue POINT_LOST = cue("point-lost", Size.STING, 0, false, 0, 0.63f,
        "kick 0 12",
        "lead 0:21 3:19 6:16 9:14 12:9",
        "low 0:9 6:4 12:9",
        "pad 0:12 6:7+11 12:9+12+16");
    /** Both teams stand on the point. */
    public static final Cue CONTESTED = cue("contested", Size.CUE, 0, false, 0, 0.46f,
        "hat 0 2 4 6",
        "low 0:9 4:9",
        "lead 0:16 2:18 4:16 6:18");
    /** Your team has their flag. */
    public static final Cue FLAG_TAKEN = cue("flag-taken", Size.CUE, 0, false, 0, 0.43f,
        "kick 0 4",
        "snare 2",
        "lead 0:12 2:19 4:16 6:21",
        "low 0:0");
    /** Your flag is gone. An alarm. */
    public static final Cue FLAG_STOLEN = cue("flag-stolen", Size.STING, 0, true, 0, 0.73f,
        "snare 0 3 6 9 12",
        "low 0:9 6:6 12:9",
        "lead 0:21 3:18 6:21 9:18 12:21",
        "horn*0.6 0:9 6:6 12:9",
        "kick 0 6 12");
    /** A flag lies on the ground. */
    public static final Cue FLAG_DROPPED = cue("flag-dropped", Size.CUE, 0, false, 0, 0.53f,
        "lead 0:19 2:16 4:9",
        "low 4:9");
    /** Your flag is safe. */
    public static final Cue FLAG_RETURNED = cue("flag-returned", Size.CUE, 0, false, 0, 0.46f,
        "lead 0:9 2:12 4:19",
        "pad 4:12",
        "low 0:9 4:0");
    /** Your team scored. */
    public static final Cue SCORED = cue("scored", Size.STING, 0, true, 0, 0.68f,
        "kick 0 4 10",
        "snare 2 8",
        "lead 0:12 2:12 4:19 8:21 10:24",
        "horn*0.7 4:12 10:12+16+19",
        "pad 10:12+16",
        "low 0:0 10:0",
        "entity.villager.celebrate*0.35 10@1 12@1.2");
    /** They scored. */
    public static final Cue CONCEDED = cue("conceded", Size.STING, 0, false, 0, 0.81f,
        "kick 0 12",
        "lead 0:19 4:16 8:12 12:9",
        "trumpet_oxidized*0.5 12:9",
        "low 0:4 12:9",
        "pad 12:9+12");
    /** Your team destroyed their base. */
    public static final Cue BASE_DESTROYED = cue("base-destroyed", Size.STING, 0, false, 0, 0.6f,
        "entity.generic.explode*0.12 0@1.2",
        "lead 2:12 4:16 6:19 10:24",
        "horn*0.6 10:12+19",
        "kick 2 6 10",
        "low 2:0 10:0",
        "pad 10:12+16");
    /** Your base is gone. No more respawns. */
    public static final Cue BASE_LOST = cue("base-lost", Size.STING, 0, true, 0, 0.71f,
        "entity.generic.explode*0.2 0@0.8",
        "low 3:9 9:6 15:9",
        "lead 3:21 7:18 11:16 15:9",
        "kick 3 9 15",
        "didgeridoo*0.5 15:9");
    /** The bomb is set. */
    public static final Cue BOMB_PLANTED = cue("bomb-planted", Size.STING, 0, true, 0, 0.84f,
        "lead 0:21 2:21 4:21 8:18 12:18",
        "low 0:9 8:6 12:6",
        "kick 0 8 12",
        "bit 0:21 2:21 4:21 8:18 12:18");
    /** The bomb ticks. Play it faster toward the end. */
    public static final Cue BOMB_BEEP = cue("bomb-beep", Size.TAP, 0, false, 0, 0.91f,
        "bit 0:24",
        "top 0:24");
    /** The bomb is off. The danger note resolves. */
    public static final Cue BOMB_DEFUSED = cue("bomb-defused", Size.STING, 0, true, 0, 0.81f,
        "hat 0 3",
        "lead 0:18 3:16 6:19 9:24",
        "low 0:6 3:4 9:0",
        "pad 9:12+16",
        "top 11:19 13:24");
    /** The bomb went off. */
    public static final Cue BOMB_EXPLODED = cue("bomb-exploded", Size.STING, 0, true, 0, 0.67f,
        "entity.generic.explode*0.35 0@0.8",
        "kick 0 4 12",
        "low 0:9 4:4 12:9",
        "lead 4:16 8:12 12:9",
        "pad 12:9+12+16");
    /** A checkpoint. The signature, fast. */
    public static final Cue CHECKPOINT = cue("checkpoint", Size.CUE, 0, false, 0, 0.62f,
        "hat 0 2 4",
        "lead 0:12 2:19 4:24",
        "top 4:12");
    /** A lap is done. */
    public static final Cue LAP = cue("lap", Size.CUE, 0, false, 0, 0.48f,
        "snare 0 2",
        "lead 0:12 2:12 5:19",
        "pad 5:12+16");
    /** The last lap. */
    public static final Cue FINAL_LAP = cue("final-lap", Size.STING, 0, true, 0, 0.65f,
        "snare 0 2 4 7 9 11",
        "kick 7 11",
        "lead 0:19 2:19 4:19 7:24 9:19 11:24",
        "horn*0.6 7:12 9:7 11:12+19",
        "low 0:7 7:0 11:0");
    /** You crossed the finish line. */
    public static final Cue FINISH = cue("finish", Size.STING, 0, true, 0, 0.61f,
        "snare 0 1 2 3 12",
        "kick 4 8 14",
        "lead 0:12 2:16 4:19 8:24 12:21 14:24",
        "pad 4:12+16 8:12+16+19 14:12+16+19",
        "low 4:0 8:0 12:5 14:0",
        "top 16:12 18:19 20:24");
    /** Better than you ever did. */
    public static final Cue PERSONAL_BEST = cue("personal-best", Size.STING, 0, false, 0, 0.57f,
        "lead 0:16 2:19 4:24 8:21 10:24",
        "pad 4:12+16 8:9+12 10:12+16+19",
        "low 4:0 8:5 10:0",
        "top 12:16 14:19 16:24");
    /** Better than anyone on the server. */
    public static final Cue RECORD = cue("record", Size.FANFARE, 0, true, 0, 0.59f,
        "snare 0 2 4 6 14 16 32 33",
        "kick 8 18 26 34",
        "horn*0.7 0:12 2:12 4:12 6:16 8:19 14:16 16:19 18:12+24 26:9+21 30:11+23 34:12+16+19",
        "lead 8:19 14:16 16:19 18:24 22:19 26:21 28:24 30:23 32:21 34:24",
        "pad 8:12+16 18:12+16+19 26:5+9+12 30:7+11+14 34:12+16+19",
        "low 0:0 8:0 18:0 26:5 30:7 34:0",
        "top 36:12 38:16 40:19 42:24",
        "entity.firework_rocket.twinkle*0.12 42@1.2");
    /** Enemies are coming. */
    public static final Cue WAVE_START = cue("wave-start", Size.STING, 0, true, 0, 0.84f,
        "item.goat_horn.sound.1*0.3 0@1.06",
        "kick 0 4 8 10 12",
        "snare 13 14 15",
        "low 0:7 8:7 12:9");
    /** The wave is beaten. */
    public static final Cue WAVE_CLEARED = cue("wave-cleared", Size.STING, 0, false, 0, 0.58f,
        "kick 0 6 12",
        "lead 0:12 3:16 6:19 9:16 12:24",
        "pad 6:12+16 12:12+16+19",
        "low 0:0 6:4 12:0",
        "top 14:19 16:24");
    /** A boss is here. */
    public static final Cue BOSS_APPEARS = cue("boss-appears", Size.FANFARE, 0, true, 0, 0.77f,
        "kick 0 8 16 24 28 32 40",
        "low 0:9 8:9 16:6 24:9 32:6 40:9",
        "didgeridoo*0.6 0:9 16:6 32:6 40:9",
        "trumpet_weathered*0.8 0:9 4:12 8:16 16:18 24:21 28:19 32:18 40:9+21",
        "lead 24:21 28:19 32:18 36:16 40:21",
        "pad 40:9+12+16",
        "entity.ender_dragon.growl*0.1 16@0.75",
        "snare 34 35 36 37 38 39");
    /** The boss changes its attacks. */
    public static final Cue BOSS_PHASE = cue("boss-phase", Size.STING, 0, true, 0, 0.71f,
        "entity.ender_dragon.growl*0.08 0@0.9",
        "kick 0 6 9 12",
        "low 0:9 6:6 12:9",
        "lead 0:21 3:18 6:21 9:24 12:21",
        "trumpet_weathered*0.6 0:9 6:6 9:12 12:9");
    /** The boss is almost beaten. */
    public static final Cue BOSS_LOW = cue("boss-low", Size.STING, 0, true, 0, 0.75f,
        "kick 0 3 6 9",
        "low 0:9 3:9 6:9 9:4",
        "lead 0:16 3:19 6:21 9:19 12:24",
        "hat 0 3 6 9 12");
    /** The boss is beaten. The dark tune turns home. */
    public static final Cue BOSS_DOWN = cue("boss-down", Size.FANFARE, 0, true, 0, 0.65f,
        "entity.generic.explode*0.15 0@0.8",
        "low 0:9 8:4 16:5 22:7 28:0 34:5 40:7 46:0",
        "lead 0:9 4:12 8:16 12:19 16:21 22:23 28:24 34:21 37:24 40:23 43:19 46:24",
        "horn*0.6 16:9+17 22:11+14 28:12+16+19 34:9+17 40:11+19 46:12+16+19",
        "pad 0:9+12 8:7+11+16 16:9+12 22:7+14 28:12+16+19 34:5+12 40:7+14 46:12+16+19",
        "kick 0 8 16 22 28 34 40 46",
        "snare 25 26 27 43 44 45",
        "top 48:12 50:16 52:19 54:24",
        "entity.firework_rocket.blast*0.12 28@1 46@1.2",
        "entity.firework_rocket.twinkle*0.12 50@1.1");
    /** The safe zone will shrink soon. */
    public static final Cue ZONE_WARNING = cue("zone-warning", Size.STING, 0, true, 0, 0.79f,
        "hat 0 5 10",
        "lead 0:14 5:14 10:14",
        "low 0:7 5:6 10:6",
        "kick 0 5 10");
    /** The safe zone shrinks now. */
    public static final Cue ZONE_CLOSING = cue("zone-closing", Size.STING, 0, true, 0, 1.09f,
        "low 0:9 8:6 16:9",
        "trumpet_weathered*0.7 0:16 8:18 16:16",
        "kick 0 8 16",
        "lead 0:21 8:18 16:21");
    /** You are outside and losing health. */
    public static final Cue ZONE_DAMAGE = cue("zone-damage", Size.TAP, 0, false, 0, 0.27f,
        "hat 0@0.7",
        "low 0:6",
        "pad 0:6+12");
    /** A supply drop falls from the sky. */
    public static final Cue SUPPLY_DROP = cue("supply-drop", Size.STING, 0, false, 0, 0.89f,
        "entity.firework_rocket.launch*0.35 0@0.8",
        "top 4:24 6:21 8:19 10:16 12:12",
        "pad 4:12 12:7+12",
        "lead 14:19",
        "kick 14");
    /** Your team bought an upgrade. */
    public static final Cue TEAM_UPGRADE = cue("team-upgrade", Size.CUE, 0, false, 0, 0.46f,
        "block.anvil.use*0.08 0@1.4",
        "lead 0:12 2:14 4:16 6:19",
        "pad 6:12+16",
        "low 0:0");
    /** The search begins. */
    public static final Cue SEEKERS_RELEASED = cue("seekers-released", Size.STING, 0, true, 0, 0.78f,
        "kick 0 4 8 12",
        "horn*0.6 0:9 4:9 8:16",
        "low 0:9 8:6 12:9",
        "lead 8:21 10:18 12:21");
    /** You were found. */
    public static final Cue FOUND = cue("found", Size.CUE, 0, true, 0, 0.63f,
        "snare 0",
        "lead 0:24 2:18 4:9",
        "low 4:9");
    /** You are it. */
    public static final Cue TAGGED = cue("tagged", Size.CUE, 0, true, 0, 0.59f,
        "kick 8",
        "lead 0:16 2:18 4:16 6:18 8:9",
        "low 8:9");
    /** Someone else is it now. */
    public static final Cue TAG_PASSED = cue("tag-passed", Size.CUE, 0, false, 0, 0.51f,
        "lead 0:9 2:16 4:19",
        "pad 4:12",
        "low 0:9");
    /** Everyone stop: a meeting. */
    public static final Cue MEETING_CALLED = cue("meeting-called", Size.STING, 0, true, 0, 0.58f,
        "block.bell.use*0.35 0@1.2 4@1.2 8@1.2 12@1.2",
        "horn*0.6 0:21 4:18 8:21 12:18",
        "kick 0 4 8 12",
        "low 0:9 4:6 8:9 12:6",
        "lead 12:24");
    /** The vote sends someone out. */
    public static final Cue VOTED_OUT = cue("voted-out", Size.STING, 0, false, 0, 0.75f,
        "snare 0 1 2 3 4 5 6 7",
        "lead 8:16 12:14 16:9",
        "low 8:4 16:9",
        "kick 8 16");
    /** The next part begins: building, voting, shopping. */
    public static final Cue PHASE = cue("phase", Size.CUE, 0, false, 0, 0.53f,
        "hat 0 4",
        "lead 0:12 4:16",
        "pad 0:7 4:12",
        "low 0:0");
    /** Someone stepped into a trap. */
    public static final Cue TRAP_SPRUNG = cue("trap-sprung", Size.CUE, 0, true, 0, 0.61f,
        "block.tripwire.click_on*0.4 0@1",
        "snare 1",
        "lead 1:21 3:18 5:9",
        "low 5:9");

    // ---- Abilities and items

    /** A cooldown is over. */
    public static final Cue ABILITY_READY = cue("ability-ready", Size.CUE, 0, false, 0, 1.12f,
        "top 0:19 2:24",
        "pad 2:12+19");
    /** An ability goes off. */
    public static final Cue ABILITY_USED = cue("ability-used", Size.TAP, 0, false, 0, 0.37f,
        "entity.breeze.shoot*0.2 0@1.3",
        "lead 0:12 1:16 2:19");
    /** Your cast or channel was broken off. */
    public static final Cue INTERRUPTED = cue("interrupted", Size.CUE, 0, false, 0, 0.51f,
        "lead 0:16 2:12",
        "low 3:9",
        "pad 3:9+12",
        "block.fire.extinguish*0.1 3@1.4");
    /** Not enough mana, stamina or charge. */
    public static final Cue NO_MANA = cue("no-mana", Size.TAP, 0, false, 0, 0.66f,
        "block.fire.extinguish*0.12 0@1.6",
        "pad 0:9 2:4");
    /** The big one is ready. */
    public static final Cue ULTIMATE_READY = cue("ultimate-ready", Size.STING, 0, false, 0, 0.72f,
        "lead 0:12 2:16 4:19 7:24",
        "pad 7:12+16+19",
        "low 7:0",
        "top 7:12 9:19 11:24");
    /** The big one goes off. */
    public static final Cue ULTIMATE_USED = cue("ultimate-used", Size.CUE, 0, true, 0, 0.46f,
        "item.trident.thunder*0.08 0@1.2",
        "kick 0 4",
        "low 0:0 4:0",
        "lead 0:12 2:19 4:24",
        "horn*0.7 4:12+19",
        "pad 4:12+16");
    /** Charging. One step for every tenth. */
    public static final Cue CHARGE = cue("charge", Size.TAP, 10, false, 0, 0.35f,
        "hat*0.4 0@1.8",
        "horn*0.4 0:0",
        "low 0:0");
    /** Fully charged. Let go. */
    public static final Cue CHARGED = cue("charged", Size.CUE, 0, false, 0, 0.82f,
        "top 0:24 2:24",
        "pad 0:12+19 2:12+19");
    /** A hit in a combo. Go up one step each time. */
    public static final Cue COMBO = cue("combo", Size.TAP, 10, false, 0, 0.71f,
        "hat 0@1.3",
        "top 0:0",
        "pad 0:0");
    /** The combo is over. */
    public static final Cue COMBO_LOST = cue("combo-lost", Size.CUE, 0, false, 0, 0.91f,
        "hat 0@0.8",
        "pad 0:21 1:16 2:12 3:9");
    /** A good effect starts. */
    public static final Cue BUFF = cue("buff", Size.CUE, 0, false, 0, 0.99f,
        "pad 0:12 2:16 4:21 6:24",
        "top 6:12");
    /** A good effect ends. */
    public static final Cue BUFF_OVER = cue("buff-over", Size.CUE, 0, false, 0, 1.05f,
        "pad 0:24 2:21 4:16 6:12",
        "top 0:24*0.5 6:12*0.4");
    /** A bad effect hits you. */
    public static final Cue DEBUFF = cue("debuff", Size.CUE, 0, false, 0, 0.98f,
        "pad 0:21 2:18 4:16 6:9",
        "didgeridoo*0.5 6:9");
    /** You can't move. */
    public static final Cue STUNNED = cue("stunned", Size.CUE, 0, true, 0, 0.98f,
        "entity.player.hurt_freeze*0.25 0@1.2",
        "top 0:24 1:21 2:19 3:16",
        "low 3:9");
    /** One part of a reload. */
    public static final Cue RELOAD_STEP = cue("reload-step", Size.TAP, 3, false, 0, 0.84f,
        "block.lever.click*0.3 0@0.8",
        "hat 1@1.2",
        "pad 0:7");
    /** Loaded. */
    public static final Cue RELOADED = cue("reloaded", Size.CUE, 0, false, 0, 1.23f,
        "block.lever.click*0.3 0@1.2",
        "item.crossbow.loading_end*0.35 1@1",
        "pad 0:12 2:19");
    /** Nothing left to shoot. */
    public static final Cue OUT_OF_AMMO = cue("out-of-ammo", Size.TAP, 0, false, 0, 0.64f,
        "block.dispenser.fail*0.25 0@1.5",
        "hat 0@0.7",
        "low 0:9");
    /** Gear is about to break. */
    public static final Cue ITEM_LOW = cue("item-low", Size.CUE, 0, true, 0, 0.86f,
        "cow_bell*0.4 0:9 3:9",
        "lead 0:16 3:16");
    /** Gear broke. */
    public static final Cue ITEM_BROKEN = cue("item-broken", Size.CUE, 0, true, 0, 0.58f,
        "entity.item.break*0.3 0@0.9",
        "lead 1:16 3:12 5:9",
        "low 5:9");
    /** Gear is repaired. */
    public static final Cue REPAIRED = cue("repaired", Size.CUE, 0, false, 0, 0.57f,
        "block.anvil.use*0.08 0@1.5",
        "lead 0:9 2:12 4:16",
        "top 4:16");
    /** Gear or a skin goes on. */
    public static final Cue EQUIPPED = cue("equipped", Size.TAP, 0, false, 0, 0.77f,
        "item.armor.equip_diamond*0.4 0@1.1",
        "pad 0:12 2:16");
    /** Your pet comes to you. */
    public static final Cue PET_CALLED = cue("pet-called", Size.CUE, 0, false, 0, 0.66f,
        "lead 0:19 2:21 4:24",
        "pad 4:12",
        "top 6:24");
    /** Your pet goes home. */
    public static final Cue PET_DISMISSED = cue("pet-dismissed", Size.CUE, 0, false, 0, 0.65f,
        "lead 0:24 2:21 4:19",
        "pad 4:7",
        "top 0:24");
    /** Your pet died. */
    public static final Cue PET_DIED = cue("pet-died", Size.STING, 0, false, 0, 0.8f,
        "lead 0:16 5:14 10:12 15:9",
        "pad 0:9+12 15:9+12",
        "low 0:9 15:9");

    // ---- Rewards

    /** A coin or a small pickup. Go up one step for each one in a row. */
    public static final Cue COIN = cue("coin", Size.TAP, 7, false, 0, 0.68f,
        "entity.experience_orb.pickup*0.08 0@1.17",
        "top 0:2 1:7",
        "pad 0:2");
    /** A little experience. */
    public static final Cue XP = cue("xp", Size.TAP, 10, false, 0, 0.41f,
        "hat*0.4 0@1.5",
        "top 0:0",
        "pad 0:0");
    /** A lot of coins at once. */
    public static final Cue PAYDAY = cue("payday", Size.CUE, 0, false, 0, 0.63f,
        "top 0:12 1:14 2:16 3:19 4:21 5:24",
        "pad 0:7 5:12+16+19",
        "lead 5:24");
    /** You bought something. */
    public static final Cue BOUGHT = cue("bought", Size.CUE, 0, false, 0, 0.76f,
        "block.chain.place*0.25 0@1.4 4@1.6",
        "lead 0:16 2:19",
        "top 4:24");
    /** You sold something. */
    public static final Cue SOLD = cue("sold", Size.CUE, 0, false, 0, 0.76f,
        "block.chain.place*0.25 0@1.6 4@1.4",
        "lead 0:19 2:16",
        "top 4:24");
    /** Another player paid you. */
    public static final Cue PAYMENT = cue("payment", Size.CUE, 0, false, 0, 0.98f,
        "block.chain.place*0.25 2@1.5",
        "top 0:16 1:19 2:24",
        "pad 2:12+16");
    /** Not enough money. */
    public static final Cue CANT_AFFORD = cue("cant-afford", Size.CUE, 0, false, 0, 0.57f,
        "low 0:16 2:12 4:9",
        "pad 0:16 2:12 4:9");
    /** A Poor item. Even junk has a sound. */
    public static final Cue DROP_POOR = cue("drop-poor", Size.TAP, 0, false, 0, 0.7f,
        "hat 0@0.8",
        "pad 0:12 2:7");
    /** A Common item. */
    public static final Cue DROP_COMMON = cue("drop-common", Size.TAP, 0, false, 0, 0.65f,
        "entity.item.pickup*0.15 0@1.2",
        "pad 0:12 2:12");
    /** An Uncommon item. Each rarity adds a note to the one before. */
    public static final Cue DROP_UNCOMMON = cue("drop-uncommon", Size.CUE, 0, false, 0, 0.72f,
        "lead 0:12 2:16",
        "top 2:16");
    /** A Rare item. */
    public static final Cue DROP_RARE = cue("drop-rare", Size.CUE, 0, false, 0, 0.59f,
        "lead 0:12 2:16 4:19",
        "pad 4:12",
        "top 4:19");
    /** An Epic item. */
    public static final Cue DROP_EPIC = cue("drop-epic", Size.STING, 0, false, 0, 0.58f,
        "lead 0:12 2:16 4:19 6:21",
        "pad 4:12+16 6:9+12",
        "low 0:0 6:9",
        "top 6:21 8:16 10:21");
    /** A Legendary item. The tune gets home. */
    public static final Cue DROP_LEGENDARY = cue("drop-legendary", Size.STING, 0, false, 0, 0.5f,
        "kick 9 16",
        "lead 0:12 2:16 4:19 6:21 9:24 14:21 16:24",
        "pad 4:12+16 9:12+16+19 14:9+17 16:12+16+19",
        "horn*0.5 9:12+16+19 14:9+17 16:12+19",
        "low 0:0 6:9 9:0 14:5 16:0",
        "top 18:12 20:16 22:19 24:24",
        "entity.firework_rocket.twinkle*0.12 9@1.2");
    /** A Mythic item. Home, then a second verse. */
    public static final Cue DROP_MYTHIC = cue("drop-mythic", Size.FANFARE, 0, true, 0, 0.57f,
        "lead 0:12 2:16 4:19 6:21 9:24 15:21 17:24 19:21 21:19 24:16 27:19 30:21 33:23 36:24",
        "pad 4:12+16 9:12+16+19 15:5+9+12 21:7+11+14 24:9+12 30:5+9+12 33:7+11+14 36:12+16+19",
        "horn*0.6 9:12+19 15:9+17 30:12 33:14 36:12+16+19",
        "low 0:0 6:9 9:0 15:5 21:7 24:9 30:5 33:7 36:0",
        "kick 9 15 21 24 30 36",
        "snare 28 29 34 35",
        "top 38:12 40:16 42:19 44:24",
        "entity.firework_rocket.twinkle*0.12 9@1.2 36@1");
    /** A Divine item. It starts in silence and opens up. */
    public static final Cue DROP_DIVINE = cue("drop-divine", Size.FANFARE, 0, true, 0, 0.62f,
        "top 0:24 4:19 8:21 12:16 16:19 20:12",
        "pad 0:12+19 8:9+16 16:7+14 24:0+7 25:12 26:16 27:19 34:5+9+12 40:7+11+14 46:12+16+19",
        "lead 24:12 27:19 30:24 34:21 37:21 40:23 46:24",
        "horn*0.6 30:12+16 34:9+12 40:11+14 46:12+16+19",
        "low 0:0 8:9 16:7 24:0 34:5 40:7 46:0",
        "kick 24 34 46",
        "block.bell.use*0.2 24@0.97 46@0.97",
        "entity.firework_rocket.twinkle*0.12 46@1.2");
    /** A Special or seasonal item. It dances. */
    public static final Cue DROP_SPECIAL = cue("drop-special", Size.STING, 0, false, 0, 0.73f,
        "hat 0 2 4 6 8 10 12",
        "lead 0:19 2:24 4:19 6:24 8:21 10:19 12:24",
        "pad 0:12 4:16 8:9 12:12+16",
        "top 12:12 14:19");
    /** A crate opens. The item's own cue comes right after. */
    public static final Cue CRATE_OPEN = cue("crate-open", Size.CUE, 0, false, 0, 0.71f,
        "block.vault.open_shutter*0.2 0@1.1",
        "pad 4:0 5:7 6:12 7:16 8:19",
        "top 8:12");
    /** A new level. */
    public static final Cue LEVEL_UP = cue("level-up", Size.STING, 0, false, 0, 0.48f,
        "kick 0 10 16",
        "lead 0:12 3:16 6:19 10:24 14:21 16:24",
        "pad 0:7 6:12 10:12+16+19 14:9+17 16:12+16+19",
        "low 0:0 6:7 10:0 14:5 16:0",
        "horn*0.5 10:12+19 16:12+19",
        "top 18:12 20:19 22:24");
    /** A skill went up. */
    public static final Cue SKILL_UP = cue("skill-up", Size.CUE, 0, false, 0, 0.55f,
        "lead 0:12 2:16 5:21 7:24",
        "pad 7:12+19",
        "top 7:12");
    /** Every tenth level, a prestige, a finished collection. */
    public static final Cue MILESTONE = cue("milestone", Size.FANFARE, 0, false, 0, 0.6f,
        "horn*0.6 0:12 2:12 4:16 8:19 12:16 14:19 16:12+19 24:9+17 28:11+19 32:12+16+19",
        "lead 8:19 12:16 14:19 16:24 20:19 24:21 26:24 28:23 30:19 32:24",
        "pad 8:12+16 16:12+16+19 24:5+9+12 28:7+11+14 32:12+16+19",
        "low 0:0 8:0 16:0 20:4 24:5 28:7 32:0",
        "kick 8 16 24 32",
        "snare 0 2 4 12 14 20 30 31",
        "top 34:12 36:16 38:19 40:24");
    /** A new rank. */
    public static final Cue RANK_UP = cue("rank-up", Size.FANFARE, 0, false, 0, 0.55f,
        "snare 0 2 4 10 11 33 34 35",
        "kick 6 18 24 30 36",
        "horn*0.7 0:12 2:12 4:12 6:19 12:16 14:19 18:12+24 24:9+21 27:11+19 30:12+16+19 36:12+16+19",
        "lead 6:19 12:16 14:19 18:24 24:21 27:23 30:24 33:19 36:24",
        "pad 6:12+16 18:12+16+19 24:5+9+12 27:7+11+14 30:12+16 36:12+16+19",
        "low 0:0 6:0 12:4 18:0 24:5 27:7 30:0 33:7 36:0",
        "top 38:12 40:19 42:24");
    /** A new quest. A question that wants an answer. */
    public static final Cue QUEST_NEW = cue("quest-new", Size.CUE, 0, false, 0, 0.56f,
        "lead 0:12 3:19 6:16",
        "pad 0:7 6:12",
        "top 6:21");
    /** One goal of a quest is done. Go up one step for each. */
    public static final Cue QUEST_STEP = cue("quest-step", Size.CUE, 5, false, 0, 0.53f,
        "lead 0:4 2:12",
        "top 2:12",
        "pad 2:4");
    /** A quest can be handed in. */
    public static final Cue QUEST_READY = cue("quest-ready", Size.CUE, 0, false, 0, 0.93f,
        "top 0:19 3:19 6:24",
        "pad 0:12 6:12+19");
    /** The quest is done. It answers the question. */
    public static final Cue QUEST_COMPLETE = cue("quest-complete", Size.STING, 0, false, 0, 0.55f,
        "kick 0 6 14",
        "snare 12 13",
        "lead 0:12 3:19 6:16 10:19 12:21 14:24",
        "pad 0:7 6:12 10:11+14 14:12+16+19",
        "low 0:0 6:9 10:7 14:0",
        "horn*0.5 14:12+16",
        "top 16:12 18:19 20:24");
    /** The quest failed. */
    public static final Cue QUEST_FAILED = cue("quest-failed", Size.STING, 0, false, 0, 0.77f,
        "lead 0:19 4:16 8:14 12:9",
        "pad 0:12 12:9+12",
        "low 0:4 8:7 12:9");
    /** The daily reward is waiting. */
    public static final Cue DAILY_READY = cue("daily-ready", Size.CUE, 0, false, 0, 1.05f,
        "top 0:12 2:16 4:19 8:19 10:24",
        "pad 0:12 10:12+16");
    /** A daily reward. Go up one step for each day in a row. */
    public static final Cue DAILY_CLAIMED = cue("daily-claimed", Size.CUE, 6, false, 0, 0.45f,
        "lead 0:2 2:4 4:7",
        "pad 4:0",
        "top 4:7");
    /** A rare feat. */
    public static final Cue ACHIEVEMENT = cue("achievement", Size.FANFARE, 0, false, 0, 0.69f,
        "lead 0:19 3:16 6:19 9:24 15:21 18:24 21:23 24:19 27:21 30:23 33:24",
        "pad 0:12 9:12+16+19 15:9+12+17 21:11+14 27:7+14 33:12+16+19",
        "low 0:0 9:0 15:5 21:7 33:0",
        "horn*0.5 9:12+19 15:9+17 21:11+19 33:12+16+19",
        "kick 9 15 21 33",
        "hat 0 3 6 12 18 24 27 30",
        "top 11:12 13:19 35:12 37:16 39:19 41:24",
        "entity.firework_rocket.twinkle*0.1 33@1.2");
    /** You found something hidden. */
    public static final Cue SECRET = cue("secret", Size.STING, 0, false, 0, 1.2f,
        "top 0:24 2:19 4:21 6:16 8:19 10:12 12:16 14:24",
        "pad 0:12 8:9 14:12+19");
    /** A trade is complete. Two sides take turns, then agree. */
    public static final Cue TRADE_DONE = cue("trade-done", Size.CUE, 0, false, 0, 0.66f,
        "block.chain.place*0.25 8@1.5",
        "lead 0:12 4:12",
        "top 2:19 6:19 8:24",
        "pad 8:12+16+19");
    /** Someone bid more than you. */
    public static final Cue OUTBID = cue("outbid", Size.CUE, 0, true, 0, 0.61f,
        "hat 0 2",
        "lead 0:19 2:14 4:9",
        "low 4:9");
    /** Going once, going twice, sold. */
    public static final Cue AUCTION_WON = cue("auction-won", Size.STING, 0, false, 0, 0.77f,
        "kick 0 5 10",
        "snare 10",
        "pad 0:7 5:9",
        "lead 10:19 12:24",
        "pad 12:12+16",
        "top 12:12");
    /** You crafted something. */
    public static final Cue CRAFTED = cue("crafted", Size.CUE, 0, false, 0, 0.72f,
        "block.smithing_table.use*0.2 0@1.2",
        "lead 2:12 4:19",
        "pad 4:12");
    /** Gear is upgraded. */
    public static final Cue UPGRADED = cue("upgraded", Size.CUE, 0, false, 0, 0.49f,
        "block.anvil.use*0.08 0@1.3",
        "lead 0:12 2:14 4:16 6:19 8:24",
        "pad 8:12+16",
        "low 8:0");
    /** The upgrade failed. */
    public static final Cue UPGRADE_FAILED = cue("upgrade-failed", Size.CUE, 0, false, 0, 0.53f,
        "block.anvil.land*0.08 0@0.8",
        "lead 0:16 3:14 6:9",
        "low 6:9");
    /** An item is enchanted. */
    public static final Cue ENCHANTED = cue("enchanted", Size.CUE, 0, false, 0, 0.89f,
        "block.enchantment_table.use*0.3 0@1.2",
        "top 2:12 4:16 6:21 8:24",
        "pad 2:9 8:12");
    /** A booster or a server-wide bonus starts. */
    public static final Cue BOOSTER_ON = cue("booster-on", Size.STING, 0, false, 0, 0.52f,
        "kick 0 4 8",
        "lead 0:12 2:12 4:19 6:19 8:24 11:21 14:24",
        "horn*0.5 8:12+19 14:12+19",
        "pad 0:12+16 8:12+16+19 11:9+17 14:12+16+19",
        "low 0:0 8:0 11:5 14:0",
        "top 16:12 18:19 20:24");
    /** The booster is over. */
    public static final Cue BOOSTER_OFF = cue("booster-off", Size.CUE, 0, false, 0, 0.71f,
        "lead 0:24 3:19 6:12",
        "pad 6:7+12",
        "top 0:24*0.5");

    // ---- World

    /** You enter a named area. */
    public static final Cue REGION_ENTER = cue("region-enter", Size.CUE, 0, false, 0, 0.64f,
        "pad 0:7 3:12",
        "top 3:12*0.6");
    /** You leave it. */
    public static final Cue REGION_LEAVE = cue("region-leave", Size.CUE, 0, false, 0, 0.65f,
        "pad 0:12 3:7",
        "top 0:12*0.6");
    /** You enter a place where players can fight. */
    public static final Cue DANGER_ZONE = cue("danger-zone", Size.CUE, 0, true, 0, 0.57f,
        "snare 0 4",
        "lead 0:9 4:9",
        "low 0:9 4:6");
    /** You are safe here. Danger resolves. */
    public static final Cue SAFE_ZONE = cue("safe-zone", Size.CUE, 0, false, 0, 0.45f,
        "lead 0:9 3:12 6:19",
        "pad 6:12+16",
        "low 0:9 6:0");
    /** You found a new place. */
    public static final Cue DISCOVERY = cue("discovery", Size.STING, 0, false, 0, 0.65f,
        "lead 0:7 5:12 10:19 16:16 20:24",
        "pad 0:0+7 10:9+12 16:4+11 20:12+16+19",
        "low 0:0 10:9 16:4 20:0",
        "top 22:19 24:24");
    /** Land is yours. */
    public static final Cue CLAIMED = cue("claimed", Size.CUE, 0, false, 0, 0.61f,
        "kick 0",
        "block.wood.place*0.35 0@0.9",
        "lead 0:12 2:19",
        "pad 2:12+16");
    /** A waypoint is set. */
    public static final Cue WAYPOINT_SET = cue("waypoint-set", Size.CUE, 0, false, 0, 1.27f,
        "item.lodestone_compass.lock*0.15 0@1",
        "top 0:12 3:19",
        "pad 0:12");
    /** You get closer to the target. Warmer is higher. */
    public static final Cue WAYPOINT_NEAR = cue("waypoint-near", Size.TAP, 10, false, 0, 0.58f,
        "top 0:0 2:0*0.5",
        "hat*0.4 0@1.5");
    /** You are there. */
    public static final Cue ARRIVED = cue("arrived", Size.CUE, 0, false, 0, 0.86f,
        "top 0:19 2:24",
        "lead 4:24",
        "pad 4:12+16");
    /** A second of standing still before a teleport. */
    public static final Cue TELEPORT_WAIT = cue("teleport-wait", Size.CUE, 5, false, 0, 1.25f,
        "hat 0 10*0.5",
        "pad 0:0 10:0*0.6");
    /** You are somewhere else. */
    public static final Cue TELEPORT = cue("teleport", Size.CUE, 0, false, 0, 0.6f,
        "entity.player.teleport*0.15 4@1.2",
        "pad 0:0 1:4 2:7 3:12 4:16 5:19 6:24",
        "top 6:12");
    /** You moved, so nothing happens. */
    public static final Cue TELEPORT_CANCELLED = cue("teleport-cancelled", Size.CUE, 0, false, 0, 0.67f,
        "pad 0:19 1:12 2:7 3:4",
        "low 5:9");
    /** A gate or a bridge opens. */
    public static final Cue GATE_OPEN = cue("gate-open", Size.CUE, 0, false, 0, 0.54f,
        "block.vault.open_shutter*0.2 0@0.9",
        "low 0:0",
        "lead 2:7 5:12 8:19");
    /** It closes. */
    public static final Cue GATE_CLOSE = cue("gate-close", Size.CUE, 0, false, 0, 0.57f,
        "block.vault.close_shutter*0.2 0@0.9",
        "lead 2:19 5:12 8:7",
        "low 8:0");
    /** A lever, a button or a plate. */
    public static final Cue SWITCH = cue("switch", Size.TAP, 0, false, 0, 1.01f,
        "block.lever.click*0.3 0@1",
        "pad 0:12");
    /** One right move in a puzzle. */
    public static final Cue PUZZLE_STEP = cue("puzzle-step", Size.CUE, 7, false, 0, 0.76f,
        "top 0:7",
        "lead 0:7",
        "pad 2:7");
    /** A wrong move. The puzzle starts over. */
    public static final Cue PUZZLE_WRONG = cue("puzzle-wrong", Size.CUE, 0, false, 0, 0.59f,
        "low 0:9 2:6",
        "pad 0:9 2:6+12");
    /** Solved. */
    public static final Cue PUZZLE_SOLVED = cue("puzzle-solved", Size.STING, 0, false, 0, 0.64f,
        "lead 0:12 2:16 4:19 6:16 8:19 10:24",
        "pad 0:7 4:12 10:12+16+19",
        "low 0:0 10:0",
        "top 12:19 14:24");
    /** A jump pad or a launch. */
    public static final Cue LAUNCH = cue("launch", Size.TAP, 0, false, 0, 0.55f,
        "entity.breeze.jump*0.3 0@1.1",
        "top 0:12 1:16 2:19 3:24",
        "pad 0:12");
    /** A new day. */
    public static final Cue SUNRISE = cue("sunrise", Size.STING, 0, false, 0, 1.3f,
        "pad 0:0 5:7 10:12 15:16 20:19",
        "lead 20:24",
        "top 20:12 23:16 26:19");
    /** Night falls. */
    public static final Cue NIGHTFALL = cue("nightfall", Size.STING, 0, false, 0, 1.14f,
        "pad 0:16 5:12 10:9 15:4",
        "low 15:9",
        "top 17:21*0.5 21:16*0.4");
    /** An event starts soon. */
    public static final Cue EVENT_SOON = cue("event-soon", Size.CUE, 0, false, 0, 0.65f,
        "hat 0 4 8",
        "lead 0:12 4:12 8:19",
        "pad 8:12");
    /** An event starts. */
    public static final Cue EVENT_START = cue("event-start", Size.STING, 0, true, 0, 0.71f,
        "snare 0 2 4",
        "kick 6 12",
        "horn*0.6 0:12 2:12 4:12 6:16 8:19 12:12+19",
        "lead 6:16 8:19 12:24",
        "pad 12:12+16+19",
        "low 0:0 12:0",
        "top 14:19 16:24");
    /** An event is over. */
    public static final Cue EVENT_END = cue("event-end", Size.STING, 0, false, 0, 0.74f,
        "lead 0:24 4:19 8:16 12:12",
        "pad 0:12 12:7+12+16",
        "low 0:0 8:7 12:0");

    // ---- Server

    /** The server restarts soon. */
    public static final Cue RESTART_SOON = cue("restart-soon", Size.STING, 0, true, 0, 0.77f,
        "block.bell.use*0.25 0@0.87",
        "lead 0:14 5:14 10:9",
        "low 0:7 5:7 10:9",
        "pad 10:9+12");
    /** The server goes down now. */
    public static final Cue RESTART_NOW = cue("restart-now", Size.STING, 0, true, 0, 1.31f,
        "pad 0:24 3:19 6:16 9:12 12:7 15:0",
        "low 15:0",
        "top 0:24 3:19");
    /** You are away. */
    public static final Cue AFK = cue("afk", Size.CUE, 0, false, 0, 0.63f,
        "pad 0:12 5:7 10:0",
        "top 0:12*0.4");
    /** You are back. */
    public static final Cue AFK_BACK = cue("afk-back", Size.CUE, 0, false, 0, 1.06f,
        "pad 0:0 5:7 10:12",
        "top 10:12*0.5");
    /** A warning, a mute or a jail notice. */
    public static final Cue PUNISHED = cue("punished", Size.STING, 0, true, 0, 0.79f,
        "block.bell.use*0.25 0@0.77 6@0.77",
        "kick 0 6 12",
        "low 0:9 6:9 12:9",
        "pad 0:9+12 12:9+12+16");
    /** A punishment is over. */
    public static final Cue LIFTED = cue("lifted", Size.CUE, 0, false, 0, 0.51f,
        "lead 0:9 3:12 6:16 9:24",
        "pad 9:12+16",
        "low 0:9 9:0");
    /** Your report reached the staff. */
    public static final Cue REPORT_SENT = cue("report-sent", Size.CUE, 0, false, 0, 0.83f,
        "hat 0 2",
        "pad 0:12 2:12 4:16",
        "top 4:16");
    /** A player needs staff. */
    public static final Cue STAFF_REPORT = cue("staff-report", Size.CUE, 0, false, 0, 1f,
        "top 0:21 3:21 6:24",
        "pad 0:12 6:12");
    /** Something looks wrong, for staff. */
    public static final Cue STAFF_ALERT = cue("staff-alert", Size.CUE, 0, true, 0, 0.68f,
        "hat 0 2 4 6",
        "lead 0:21 2:18 4:21 6:18");

    // ---- Party games

    /** A new question or task. It climbs, then waits. */
    public static final Cue QUESTION = cue("question", Size.STING, 0, false, 0, 0.72f,
        "lead 0:7 3:12 6:14 10:19",
        "pad 0:7 6:11 10:7+14",
        "low 0:7 10:7",
        "hat 3 6 10 13");
    /** Your answer is in. */
    public static final Cue ANSWER_LOCKED = cue("answer-locked", Size.TAP, 0, false, 0, 0.72f,
        "block.lever.click*0.25 0@1",
        "pad 0:7+14");
    /** Right. */
    public static final Cue ANSWER_RIGHT = cue("answer-right", Size.CUE, 0, false, 0, 0.53f,
        "lead 0:16 2:16 4:24",
        "pad 4:12+16",
        "low 4:0",
        "top 4:12 6:24");
    /** Wrong. A buzzer. */
    public static final Cue ANSWER_WRONG = cue("answer-wrong", Size.CUE, 0, false, 0, 0.39f,
        "bit 0:6+9 4:6+9 6:6+9",
        "low 0:6 4:6 6:6");
    /** A drum roll, then the answer, the theme or the winner. */
    public static final Cue REVEAL = cue("reveal", Size.STING, 0, false, 0, 0.7f,
        "snare 0*0.4 2*0.5 4*0.6 6*0.7 8*0.8 10*0.9 12 13 14",
        "kick 16",
        "low 16:0",
        "lead 16:24",
        "horn*0.6 16:12+19",
        "pad 16:12+16+19",
        "top 18:16 20:19 22:24");
    /** A wheel or a crate passes one slot. Play it slower and slower. */
    public static final Cue ROLL_TICK = cue("roll-tick", Size.TAP, 0, false, 0, 0.9f,
        "hat 0@1.6",
        "cow_bell*0.4 0:12");
    /** The wheel stops. */
    public static final Cue ROLL_STOP = cue("roll-stop", Size.CUE, 0, false, 0, 0.54f,
        "kick 4",
        "lead 0:19 2:16 4:19",
        "pad 4:12+16");
    /** Dice roll and land. */
    public static final Cue DICE = cue("dice", Size.CUE, 0, false, 0, 1.03f,
        "cow_bell*0.4 0:12 1:7 3:9 5:4",
        "hat 0@1.2 1@0.9 3@1.1 5@0.8",
        "pad 8:12+19");
    /** The top prize of a wheel, a raffle or a slot machine. */
    public static final Cue JACKPOT = cue("jackpot", Size.FANFARE, 0, true, 0, 0.63f,
        "cow_bell*0.35 0:24 2:24 4:24 6:24 8:24 10:24 12:24 14:24 16:24",
        "lead 0:24 2:19 4:16 6:24 8:19 10:16 12:24 14:19 16:16 18:24 24:21 27:24 30:23 33:21 36:24",
        "pad 0:12+16 6:12+16 12:12+16 18:12+16+19 24:9+12+17 30:7+11+14 36:12+16+19",
        "horn*0.6 18:12+19 24:9+17 30:11+14 36:12+16+19",
        "low 0:0 6:0 12:0 18:0 24:5 30:7 36:0",
        "kick 0 6 12 18 24 30 36",
        "snare 33 34 35",
        "top 38:12 40:16 42:19 44:24",
        "entity.firework_rocket.twinkle*0.12 18@1.2 36@1");
    /** So close. */
    public static final Cue NEAR_MISS = cue("near-miss", Size.CUE, 0, false, 0, 0.58f,
        "lead 0:16 2:19 4:21 8:14",
        "low 8:7",
        "hat 0 2 4");
    /** A strike, a hole in one, full marks. */
    public static final Cue PERFECT = cue("perfect", Size.STING, 0, false, 0, 0.57f,
        "kick 0 10",
        "snare 7 8 9",
        "lead 0:24 3:19 6:21 10:24",
        "horn*0.6 0:12+19 10:12+19",
        "pad 0:12+16 6:9+17 10:12+16+19",
        "low 0:0 6:5 10:0",
        "top 12:16 14:19 16:24");
    /** You move up a place. */
    public static final Cue PLACE_UP = cue("place-up", Size.CUE, 0, false, 0, 0.75f,
        "hat 0 2",
        "lead 0:16 2:19",
        "top 2:19");
    /** You drop a place. */
    public static final Cue PLACE_DOWN = cue("place-down", Size.CUE, 0, false, 0, 0.65f,
        "hat 0 2",
        "lead 0:19 2:16",
        "low 2:9");
    /** A speed boost. */
    public static final Cue BOOST = cue("boost", Size.CUE, 0, false, 0, 0.61f,
        "entity.breeze.shoot*0.2 0@1.5",
        "hat 0 2 4",
        "lead 0:12 2:19 4:24",
        "pad 0:12+19");
    /** You go the wrong way. */
    public static final Cue WRONG_WAY = cue("wrong-way", Size.CUE, 0, true, 0, 0.68f,
        "snare 0 4",
        "horn*0.7 0:18 4:18",
        "low 0:6 4:6");
    /** A second jump in the air. */
    public static final Cue DOUBLE_JUMP = cue("double-jump", Size.TAP, 0, false, 0, 0.75f,
        "entity.breeze.jump*0.2 0@1.4",
        "pad 0:12 1:19");
    /** You fell and go back. */
    public static final Cue FELL = cue("fell", Size.CUE, 0, false, 0, 0.67f,
        "pad 0:24 1:21 2:19 3:16 4:14 5:12 6:9",
        "kick 8",
        "low 8:9");
    /** You may move. */
    public static final Cue GREEN_LIGHT = cue("green-light", Size.CUE, 0, true, 0, 0.69f,
        "kick 0",
        "lead 0:12 2:19",
        "pad 0:12+16",
        "low 0:0");
    /** Freeze. */
    public static final Cue RED_LIGHT = cue("red-light", Size.CUE, 0, true, 0, 0.82f,
        "snare 0",
        "horn*0.7 0:9",
        "low 0:6",
        "pad 0:9+18");
    /** The thing in your hands ticks. Play it faster and faster. */
    public static final Cue HOT_POTATO = cue("hot-potato", Size.TAP, 0, false, 0, 0.61f,
        "cow_bell*0.5 0:18",
        "hat 0@1.3",
        "low 0:6");
    /** One square, card or collectible of a set. */
    public static final Cue SQUARE_DONE = cue("square-done", Size.CUE, 0, false, 0, 0.74f,
        "top 0:16 2:19",
        "lead 0:16 2:19",
        "hat 0");
    /** A whole row, a full set, a bingo. */
    public static final Cue LINE_DONE = cue("line-done", Size.STING, 0, false, 0, 0.58f,
        "lead 0:12 2:14 4:16 6:19 8:21 10:24",
        "pad 0:12 4:12+16 10:12+16+19",
        "horn*0.5 10:12+19",
        "low 0:0 6:5 10:0",
        "kick 10",
        "top 12:12 14:19 16:24");
    /** A tower, a trap or a wall is built. */
    public static final Cue TOWER_PLACED = cue("tower-placed", Size.CUE, 0, false, 0, 0.66f,
        "block.smithing_table.use*0.15 0@0.9",
        "kick 0",
        "pad 0:7 2:12",
        "low 2:0");
    /** An enemy got through. */
    public static final Cue LIFE_LOST = cue("life-lost", Size.CUE, 0, true, 0, 0.6f,
        "kick 0 3",
        "lead 0:21 3:16",
        "low 0:9 3:4");
    /** The next game of the evening. */
    public static final Cue NEW_MODE = cue("new-mode", Size.STING, 0, false, 0, 0.59f,
        "snare 0 2 8 9",
        "kick 4 10",
        "lead 0:12 2:16 4:21 7:19 10:16 13:19 16:24",
        "pad 4:9+17 10:12+16 16:12+16+19",
        "low 4:5 10:0 16:0",
        "top 18:19 20:24");

    // ---- Gathering

    /** A crop or a log. Go up one step for each one in a row. */
    public static final Cue HARVEST = cue("harvest", Size.TAP, 10, false, 0, 0.83f,
        "block.crop.break*0.3 0@1.1",
        "pad 0:0");
    /** A rare ore or a hidden vein. */
    public static final Cue ORE_FOUND = cue("ore-found", Size.CUE, 0, false, 0, 0.8f,
        "block.amethyst_block.hit*0.4 0@1",
        "top 0:12 2:16 4:21",
        "pad 0:9 4:9+12");
    /** Extra drops. */
    public static final Cue VEIN_BONUS = cue("vein-bonus", Size.CUE, 0, false, 0, 0.78f,
        "top 0:16 1:19 2:21 3:24",
        "lead 3:24",
        "pad 3:12+16");
    /** The whole tree comes down. */
    public static final Cue TREE_FELLED = cue("tree-felled", Size.CUE, 0, false, 0, 0.75f,
        "block.wood.break*0.3 0@0.8 5@0.6",
        "pad 0:16 2:12 5:7",
        "kick 5");
    /** A fish bites. Reel in now. */
    public static final Cue FISH_BITE = cue("fish-bite", Size.TAP, 0, true, 0, 0.65f,
        "entity.fishing_bobber.splash*0.15 0@1.3",
        "top 0:24 1:24 2:24");
    /** You land it. */
    public static final Cue FISH_CAUGHT = cue("fish-caught", Size.CUE, 0, false, 0, 0.54f,
        "entity.fishing_bobber.retrieve*0.3 0@1",
        "lead 0:12 2:16 4:21 6:24",
        "pad 6:12+16");
    /** It got away. */
    public static final Cue FISH_LOST = cue("fish-lost", Size.CUE, 0, false, 0, 0.64f,
        "lead 0:21 2:16 4:12",
        "entity.fishing_bobber.splash*0.12 4@0.9");
    /** Your bag is full. */
    public static final Cue FULL_BAG = cue("full-bag", Size.CUE, 0, false, 0, 0.65f,
        "kick*0.7 0 3",
        "pad 0:12+16 3:12+16",
        "low 0:9 3:9");

    // ---- Story

    /** A new chapter or act. */
    public static final Cue CHAPTER = cue("chapter", Size.STING, 0, false, 0, 0.65f,
        "lead 0:7 6:12 12:16 18:14 24:19",
        "pad 0:0+7 6:9+12 12:4+7 18:2+9 24:7+11+14",
        "low 0:0 6:9 12:4 18:2 24:7",
        "top 26:19 29:23");
    /** The chapter is over. */
    public static final Cue CHAPTER_DONE = cue("chapter-done", Size.STING, 0, false, 0, 0.68f,
        "lead 0:19 6:17 12:16 18:14 24:12",
        "pad 0:12+16 6:9+14 12:7+12 18:7+11 24:7+12+16",
        "low 0:0 6:5 12:4 18:7 24:0",
        "top 26:19 30:24");
    /** Something doesn't add up. */
    public static final Cue MYSTERY = cue("mystery", Size.STING, 0, false, 0, 1.04f,
        "top 0:21 4:18 8:24 12:18",
        "pad 0:9 8:6+12",
        "low 0:9 8:6");
    /** A clue. */
    public static final Cue CLUE = cue("clue", Size.CUE, 0, false, 0, 0.68f,
        "top 0:12 2:16 5:21",
        "pad 0:9 5:9+16",
        "low 0:9");
    /** A jump scare. */
    public static final Cue SCARE = cue("scare", Size.CUE, 0, true, 0, 0.51f,
        "entity.ghast.hurt*0.1 0@0.6",
        "kick 0 1",
        "horn 0:6+9",
        "low 0:6",
        "lead 0:18+24");
    /** A cold feeling. Nothing happens, yet. */
    public static final Cue EERIE = cue("eerie", Size.STING, 0, false, 0, 1.12f,
        "ambient.cave*0.15 0@1",
        "low 0:9 12:6",
        "pad 0:9 6:12 12:18");
    /** The danger is gone. */
    public static final Cue RELIEF = cue("relief", Size.STING, 0, false, 0, 0.64f,
        "pad 0:9+12 6:5+9+12 12:7+11+14 18:12+16+19",
        "lead 0:16 6:17 12:19 18:24",
        "low 0:9 6:5 12:7 18:0");
    /** A loss or a goodbye. */
    public static final Cue SAD = cue("sad", Size.STING, 0, false, 0, 0.67f,
        "lead 0:21 6:19 12:16 18:14 24:12",
        "pad 0:9+16 6:4+11 12:5+12 18:7+11 24:9+12",
        "low 0:9 6:4 12:5 18:7 24:9");
    /** Everything changes. */
    public static final Cue TWIST = cue("twist", Size.STING, 0, false, 0, 0.68f,
        "kick 0 10",
        "low 0:9 10:6",
        "lead 0:9 2:12 4:16 6:21 10:18",
        "horn*0.6 10:6+18",
        "pad 0:9+12 10:6+12");
    /** The story will remember this. */
    public static final Cue CHOICE_MADE = cue("choice-made", Size.CUE, 0, false, 0, 0.74f,
        "low 0:9",
        "pad 0:9 2:16 4:12",
        "top 6:21");
    /** One step of the tutorial is done. */
    public static final Cue TUTORIAL_STEP = cue("tutorial-step", Size.CUE, 0, false, 0, 0.6f,
        "hat 0@1.2",
        "lead 0:12 2:14 4:19",
        "top 4:19");
    /** You know how it works now. */
    public static final Cue TUTORIAL_DONE = cue("tutorial-done", Size.STING, 0, false, 0, 0.55f,
        "lead 0:12 2:14 4:19 7:16 10:21 13:24",
        "pad 0:12 4:7+14 7:9+12 10:9+17 13:12+16+19",
        "low 0:0 4:7 7:9 10:5 13:0",
        "top 15:12 17:19 19:24");
    /** A key or a missing part. */
    public static final Cue KEY_FOUND = cue("key-found", Size.CUE, 0, false, 0, 1.16f,
        "item.armor.equip_chain*0.3 0@1.3",
        "top 0:19 2:21 4:24",
        "pad 4:12");
    /** The key fits. */
    public static final Cue KEY_USED = cue("key-used", Size.CUE, 0, false, 0, 0.65f,
        "block.iron_door.open*0.15 2@1.2",
        "pad 0:7 2:12 5:16",
        "lead 5:19",
        "low 5:0");
    /** A treasure chest opens. */
    public static final Cue TREASURE = cue("treasure", Size.STING, 0, false, 0, 0.68f,
        "block.chest.open*0.3 0@0.8",
        "low 0:0 12:0",
        "pad 4:0 5:4 6:7 7:12 8:16 9:19 12:12+16+19",
        "lead 12:24 15:21 18:24",
        "horn*0.5 12:12+19",
        "top 14:12 16:16 18:19 20:24");
    /** The elevator has arrived. */
    public static final Cue ELEVATOR = cue("elevator", Size.CUE, 0, false, 0, 0.91f,
        "top 0:19 5:16",
        "pad 0:12+19 5:12+16");

    // ---- Songs

    /** The lobby or the hub. Warm and unhurried, 100 beats a minute. */
    public static final Cue LOBBY_SONG = cue("lobby-song", Size.SONG, 0, false, 768, 0.51f,
        "lead 0:16 18:19 24:21 36:19 48:16 66:12 72:14 96:12 108:14 120:17 132:16 144:14",
        "lead 192:16 210:19 216:21 228:24 240:23 258:19 264:16 288:17 300:21 312:24 324:21 336:19",
        "lead 384:21 402:24 408:21 420:16 432:19 450:16 456:19 480:17 492:21 504:19 516:17 528:16 564:12",
        "lead 576:14 594:17 600:21 612:17 624:19 642:14 648:23 672:24 696:19 708:16 720:12",
        "pad*0.7 0:0 6:12 12:7 18:12 24:16 30:12 36:7 42:12 48:9 54:16 60:12 66:16 72:21 78:16 84:12 90:16 96:5 102:12 108:9 114:12 120:17 126:12 132:9 138:12 144:7 150:14 156:11 162:14 168:19 174:14 180:11 186:14",
        "pad*0.7 192:0 198:12 204:7 210:12 216:16 222:12 228:7 234:12 240:4 246:16 252:11 258:16 264:19 270:16 276:11 282:16 288:5 294:12 300:9 306:12 312:17 318:12 324:9 330:12 336:7 342:14 348:11 354:14 360:19 366:14 372:11 378:14",
        "pad*0.7 384:9 390:16 396:12 402:16 408:21 414:16 420:12 426:16 432:4 438:16 444:11 450:16 456:19 462:16 468:11 474:16 480:5 486:12 492:9 498:12 504:17 510:12 516:9 522:12 528:0 534:12 540:7 546:12 552:16 558:12 564:7 570:12",
        "pad*0.7 576:2 582:14 588:9 594:14 600:17 606:14 612:9 618:14 624:7 630:14 636:11 642:14 648:19 654:14 660:11 666:14 672:0 678:12 684:7 690:12 696:16 702:12 708:7 714:12 720:0 726:12 732:7 738:12 744:16 750:12 756:7 762:12",
        "low*0.8 0:12 30:12 48:9 78:9 96:5 126:5 144:7 174:7",
        "low*0.8 192:12 222:12 240:4 270:4 288:5 318:5 336:7 366:7",
        "low*0.8 384:9 414:9 432:4 462:4 480:5 510:5 528:12 558:12",
        "low*0.8 576:14 606:14 624:7 654:7 672:12 702:12 720:12 750:12",
        "top*0.7 180:19 186:23 372:19 378:24 744:16 750:19 756:24",
        "hat*0.5 6/12",
        "kick*0.4 0/48");
    /** Waiting for more players. Light steps that never get tired, 120 beats a minute. */
    public static final Cue WAITING_SONG = cue("waiting-song", Size.SONG, 0, false, 320, 0.4f,
        "lead 0:12 10:16 20:19 25:16 35:19 40:14 50:19 60:14 65:11 75:14 80:12 90:16 100:21 105:16 115:12 120:17 125:16 130:14 135:12 140:9",
        "lead 160:12 170:16 180:19 185:24 195:19 200:23 210:19 220:14 225:19 235:23 240:21 250:16 260:12 265:16 275:21 280:17 290:19 300:21 310:23",
        "pad*0.7 10:7 10:12 30:7 30:16 50:11 50:14 70:11 70:19 90:12 90:16 110:12 110:21 130:9 130:12 150:9 150:17",
        "pad*0.7 170:7 170:12 190:7 190:16 210:11 210:14 230:11 230:19 250:12 250:16 270:12 270:21 290:9 290:12 310:9 310:17",
        "low*0.8 0:12 15:12 20:12 40:7 55:7 60:7 80:9 95:9 100:9 120:5 135:5 140:5",
        "low*0.8 160:12 175:12 180:12 200:7 215:7 220:7 240:9 255:9 260:9 280:5 295:5 300:5",
        "top*0.6 145:16 150:19 155:24",
        "hat*0.5 0/10 5/20",
        "kick*0.5 0/20");
    /** A shop, a trader or a menu with lots to look at. It swings, 100 beats a minute. */
    public static final Cue SHOP_SONG = cue("shop-song", Size.SONG, 0, false, 384, 0.44f,
        "lead 0:19 8:21 12:19 20:16 24:12 48:16 56:19 60:16 68:14 72:12 96:14 104:17 108:21 120:19 128:17 132:14 144:19 156:17 164:14 168:11",
        "lead 192:19 200:21 204:24 216:23 224:21 228:19 240:21 248:19 252:16 264:12 288:17 300:21 308:19 312:17 324:14 336:11 344:14 348:19",
        "pad*0.7 12:9 12:16 32:9 32:16 60:12 60:19 80:12 80:19 108:12 108:17 128:12 128:17 156:11 156:17 176:11 176:17",
        "pad*0.7 204:9 204:16 224:9 224:16 252:12 252:19 272:12 272:19 300:12 300:17 320:12 320:17 348:11 348:17 368:11 368:17",
        "low*0.8 0:12 12:16 24:19 36:16 48:9 60:12 72:16 84:12 96:14 108:17 120:21 132:17 144:7 156:11 168:14 180:11",
        "low*0.8 192:12 204:16 216:19 228:16 240:9 252:12 264:16 276:12 288:14 300:17 312:21 324:17 336:7 348:11 360:14 372:11",
        "hat*0.7 0/12 20/24*0.6",
        "snare*0.4 12/24");
    /** Building, planning or a calm puzzle. No drums, lots of air, 60 beats a minute. */
    public static final Cue BUILD_SONG = cue("build-song", Size.SONG, 0, false, 640, 0.7f,
        "lead*0.9 0:19 30:16 40:17 80:16 110:14 120:14",
        "lead*0.9 160:12 190:16 200:21 240:19 260:16 280:14",
        "lead*0.9 320:24 350:21 360:21 380:17 400:19 430:16 440:19",
        "lead*0.9 480:16 500:19 520:21 540:24 560:23 580:19 600:24",
        "pad*0.7 0:0 10:7 20:12 30:7 40:5 50:9 60:12 70:9 80:0 90:7 100:12 110:7 120:7 130:11 140:14 150:11",
        "pad*0.7 160:9 170:12 180:16 190:12 200:5 210:9 220:12 230:9 240:0 250:7 260:12 270:7 280:7 290:11 300:14 310:11",
        "pad*0.7 320:0 330:7 340:12 350:7 360:5 370:9 380:12 390:9 400:0 410:7 420:12 430:7 440:7 450:11 460:14 470:11",
        "pad*0.7 480:9 490:12 500:16 510:12 520:5 530:9 540:12 550:9 560:7 570:11 580:14 590:11 600:0 610:7 620:12 630:7",
        "low*0.6 0:12 40:5 80:12 120:7",
        "low*0.6 160:9 200:5 240:12 280:7",
        "low*0.6 320:12 360:5 400:12 440:7",
        "low*0.6 480:9 520:5 560:7 600:12",
        "top*0.5 140:19 150:23 300:14 310:19 460:19 470:23 610:16 620:19");
    /** A town, a tavern or a safe camp. A folk dance in six. */
    public static final Cue VILLAGE_SONG = cue("village-song", Size.SONG, 0, false, 384, 0.36f,
        "lead 0:12 4:14 8:16 12:19 20:16 24:19 28:21 32:19 36:16 48:17 52:19 56:21 60:24 68:21 72:19 84:14",
        "lead 96:12 100:14 104:16 108:19 116:24 120:21 124:17 128:21 132:24 140:21 144:19 148:23 152:19 156:14 160:16 164:14 168:12",
        "lead 192:21 200:16 204:21 212:24 216:19 224:16 228:19 236:23 240:21 244:19 248:17 252:16 256:17 260:21 264:19 276:16",
        "lead 288:14 292:16 296:17 300:21 308:17 312:19 316:17 320:14 324:11 332:14 336:16 340:19 344:24 348:19 352:16 356:19 360:12",
        "pad*0.7 8:7 8:12 20:7 20:12 32:7 32:12 44:7 44:12 56:9 56:12 68:9 68:12 80:11 80:14 92:11 92:14",
        "pad*0.7 104:7 104:12 116:7 116:12 128:9 128:12 140:9 140:12 152:11 152:14 164:11 164:14 176:7 176:12 188:7 188:12",
        "pad*0.7 200:12 200:16 212:12 212:16 224:11 224:16 236:11 236:16 248:9 248:12 260:9 260:12 272:7 272:12 284:7 284:12",
        "pad*0.7 296:9 296:14 308:9 308:14 320:11 320:14 332:11 332:14 344:7 344:12 356:7 356:12 368:7 368:12 380:7 380:12",
        "low*0.8 0:12 12:7 24:12 36:7 48:5 60:12 72:7 84:14",
        "low*0.8 96:12 108:7 120:5 132:12 144:7 156:14 168:12 180:7",
        "low*0.8 192:9 204:16 216:4 228:11 240:5 252:12 264:12 276:7",
        "low*0.8 288:14 300:7 312:7 324:14 336:12 348:7 360:12 372:7",
        "kick*0.4 0/24",
        "hat*0.5 8/12",
        "snare*0.3 12/24");
    /** A puzzle or a quiz. A careful waltz that thinks along. */
    public static final Cue PUZZLE_SONG = cue("puzzle-song", Size.SONG, 0, false, 480, 0.48f,
        "lead 0:12 5:16 10:19 20:16 30:17 40:14 50:17 60:16 70:12 75:16 80:19 90:14",
        "lead 120:21 130:16 140:12 150:14 155:17 160:21 170:17 180:19 190:14 200:11 210:12",
        "lead 240:24 250:19 260:16 270:21 280:17 290:12 300:19 305:16 310:12 320:16 330:19",
        "lead 360:21 370:24 375:21 380:16 390:17 400:21 405:17 410:14 420:11 425:14 430:19 440:23 450:24",
        "pad*0.7 10:7 10:12 20:7 20:12 40:9 40:12 50:9 50:12 70:7 70:12 80:7 80:12 100:11 100:14 110:11 110:14",
        "pad*0.7 130:12 130:16 140:12 140:16 160:9 160:14 170:9 170:14 190:11 190:14 200:11 200:14 220:7 220:12 230:7 230:12",
        "pad*0.7 250:7 250:12 260:7 260:12 280:9 280:12 290:9 290:12 310:7 310:12 320:7 320:12 340:11 340:14 350:11 350:14",
        "pad*0.7 370:12 370:16 380:12 380:16 400:9 400:14 410:9 410:14 430:11 430:14 440:11 440:14 460:7 460:12 470:7 470:12",
        "low*0.8 0:12 30:5 60:12 90:7",
        "low*0.8 120:9 150:14 180:7 210:12",
        "low*0.8 240:12 270:5 300:12 330:7",
        "low*0.8 360:9 390:14 420:7 450:12",
        "top*0.5 110:14 115:19 230:19 235:24 350:14 355:19 470:19 475:24",
        "hat*0.4 10/30 20/30");
    /** A round in full swing. It drives, 150 beats a minute. */
    public static final Cue BATTLE_SONG = cue("battle-song", Size.SONG, 0, false, 512, 0.33f,
        "lead 0:21 12:19 16:16 24:19 32:21 40:24 48:21 64:17 76:16 80:17 88:21 96:19 120:14",
        "lead 128:16 140:19 144:21 152:19 160:16 168:12 176:9 192:12 200:14 208:17 216:21 224:23 240:19",
        "lead 256:21 268:24 272:21 280:17 288:19 300:23 304:19 312:14 320:16 332:19 336:23 344:19 352:21",
        "lead 384:24 392:21 400:17 408:21 416:23 424:19 432:14 440:19 448:21 464:16 472:12 480:9",
        "low*0.8 0:9 4:9 8:9 12:9 16:9 20:9 24:9 28:9 32:9 36:9 40:9 44:9 48:9 52:9 56:9 60:9 64:5 68:5 72:5 76:5 80:5 84:5 88:5 92:5 96:7 100:7 104:7 108:7 112:7 116:7 120:7 124:7",
        "low*0.8 128:9 132:9 136:9 140:9 144:9 148:9 152:9 156:9 160:9 164:9 168:9 172:9 176:9 180:9 184:9 188:9 192:5 196:5 200:5 204:5 208:5 212:5 216:5 220:5 224:7 228:7 232:7 236:7 240:7 244:7 248:7 252:7",
        "low*0.8 256:5 260:5 264:5 268:5 272:5 276:5 280:5 284:5 288:7 292:7 296:7 300:7 304:7 308:7 312:7 316:7 320:4 324:4 328:4 332:4 336:4 340:4 344:4 348:4 352:9 356:9 360:9 364:9 368:9 372:9 376:9 380:9",
        "low*0.8 384:5 388:5 392:5 396:5 400:5 404:5 408:5 412:5 416:7 420:7 424:7 428:7 432:7 436:7 440:7 444:7 448:9 452:9 456:9 460:9 464:9 468:9 472:9 476:9 480:9 484:9 488:9 492:9 496:9 500:9 504:9 508:9",
        "horn*0.4 0:9 0:16 32:9 32:16 64:5 64:12 96:7 96:14",
        "horn*0.4 128:9 128:16 160:9 160:16 192:5 192:12 224:7 224:14",
        "horn*0.4 256:5 256:12 288:7 288:14 320:4 320:14 352:9 352:16",
        "horn*0.4 384:5 384:12 416:7 416:14 448:9 448:16 480:9 480:16",
        "pad*0.6 8:16 24:21 40:16 56:21 72:12 88:17 104:14 120:19",
        "pad*0.6 136:16 152:21 168:16 184:21 200:12 216:17 232:14 248:19",
        "pad*0.6 264:12 280:17 296:14 312:19 328:16 344:19 360:16 376:21",
        "pad*0.6 392:12 408:17 424:14 440:19 456:16 472:21 488:16 504:21",
        "kick*0.8 0/16 12/64",
        "snare*0.7 8/16 500 508 510",
        "hat*0.6 0/8 4/16");
    /** A race, parkour or anything on a clock. Fast and bright, 200 beats a minute. */
    public static final Cue RACE_SONG = cue("race-song", Size.SONG, 0, false, 384, 0.3f,
        "lead 0:12 3:16 6:19 9:24 15:19 18:24 24:23 27:19 33:14 36:19 48:21 54:17 57:21 60:24 66:21 69:17 72:19 78:14 81:19 84:23",
        "lead 96:12 99:16 102:19 105:24 111:19 114:24 120:21 126:24 129:21 132:16 144:17 147:19 150:21 156:24 159:21 162:19 165:17 168:19",
        "lead 192:21 195:21 201:21 204:24 210:21 216:17 219:17 225:17 228:21 234:17 240:19 243:19 249:19 252:24 258:19 264:14 267:19 270:23 276:19",
        "lead 288:21 291:21 297:24 300:21 303:19 306:16 312:17 318:21 324:24 330:21 336:23 342:19 348:14 354:19 360:23 363:23 369:23 372:23",
        "low*0.8 0:12 9:12 12:12 18:12 24:7 33:7 36:7 42:7 48:5 57:5 60:5 66:5 72:7 81:7 84:7 90:7",
        "low*0.8 96:12 105:12 108:12 114:12 120:9 129:9 132:9 138:9 144:5 153:5 156:5 162:5 168:7 177:7 180:7 186:7",
        "low*0.8 192:9 201:9 204:9 210:9 216:5 225:5 228:5 234:5 240:12 249:12 252:12 258:12 264:7 273:7 276:7 282:7",
        "low*0.8 288:9 297:9 300:9 306:9 312:5 321:5 324:5 330:5 336:7 345:7 348:7 354:7 360:7 369:7 372:7 378:7",
        "pad*0.6 3:7 9:12 15:16 21:12 27:11 33:14 39:19 45:14 51:9 57:12 63:17 69:12 75:11 81:14 87:19 93:14",
        "pad*0.6 99:7 105:12 111:16 117:12 123:12 129:16 135:21 141:16 147:9 153:12 159:17 165:12 171:11 177:14 183:19 189:14",
        "pad*0.6 195:12 201:16 207:21 213:16 219:9 225:12 231:17 237:12 243:7 249:12 255:16 261:12 267:11 273:14 279:19 285:14",
        "pad*0.6 291:12 297:16 303:21 309:16 315:9 321:12 327:17 333:12 339:11 345:14 351:19 357:14 363:11 369:14 375:19 381:14",
        "kick*0.7 0/6",
        "snare*0.5 6/12 375 381",
        "hat*0.6 3/6");
    /** Hide and seek, a hidden killer, a dark dungeon. A heartbeat and a note that is wrong. */
    public static final Cue HUNT_SONG = cue("hunt-song", Size.SONG, 0, false, 640, 0.94f,
        "lead*0.8 0:21 80:18 160:16 240:18 270:16",
        "lead*0.8 320:21 350:24 400:18 480:16 500:18 520:16 540:12 560:9",
        "pad*0.7 0:9+12 80:6+12 160:9+16 240:6+12 320:9+12 400:6+12 480:4+11 560:9+12",
        "low*0.8 0:9 6:9*0.6 80:6 86:6*0.6 160:9 166:9*0.6 240:6 246:6*0.6 320:9 326:9*0.6 400:6 406:6*0.6 480:4 486:4*0.6 560:9 566:9*0.6",
        "kick*0.6 0/40 6/40*0.6",
        "top*0.3 70:18 230:24 390:21 550:18",
        "hat*0.3 20/40");
    /** A boss fight. A stomping riff that keeps stepping on the danger note, 150 beats a minute. */
    public static final Cue BOSS_SONG = cue("boss-song", Size.SONG, 0, false, 512, 0.33f,
        "horn*0.8 0:9 24:12 32:18 64:16 80:12 96:9",
        "horn*0.8 128:9 144:16 160:21 184:18 192:19 208:16 224:18",
        "horn*0.8 256:17 280:21 288:24 304:21 320:19 344:14 352:23 368:19",
        "horn*0.8 384:21 400:18 416:16 432:12 448:9 464:6 480:9",
        "low*0.9 0:9 8:9 12:12 20:9 24:6 32:9 40:9 44:12 52:9 56:6 64:9 72:9 76:12 84:9 88:6 96:9 104:9 108:12 116:9 120:6",
        "low*0.9 128:9 136:9 140:12 148:9 152:6 160:9 168:9 172:12 180:9 184:6 192:9 200:9 204:12 212:9 216:6 224:9 232:9 236:12 244:9 248:6",
        "low*0.9 256:5 264:5 268:9 276:5 280:4 288:5 296:5 300:9 308:5 312:4 320:7 328:7 332:11 340:7 344:6 352:7 360:7 364:11 372:7 376:6",
        "low*0.9 384:9 392:9 396:12 404:9 408:6 416:9 424:9 428:12 436:9 440:6 448:9 456:9 460:12 468:9 472:6 480:9 488:9 492:12 500:9 504:6",
        "lead*0.6 128:21 132:16 144:21 148:16 160:21 164:16 176:21 180:16 192:21 196:16 208:21 212:16 224:21 228:16 240:21 244:16",
        "lead*0.6 256:21 260:17 272:21 276:17 288:21 292:17 304:21 308:17 320:23 324:19 336:23 340:19 352:23 356:19 368:23 372:19",
        "lead*0.6 384:21 388:16 400:21 404:16 416:21 420:16 432:21 436:16 448:21 452:16 464:21 468:16 480:21 484:16 496:21 500:16",
        "didgeridoo*0.5 0:9 64:9 128:9 192:9 256:5 320:7 384:9 448:9",
        "kick 0/16 12/32",
        "snare*0.8 8/16 506 508 510",
        "hat*0.6 0/8 4/8*0.6");
    /** The last minute. A clock and a tune that keeps climbing. It starts right after final-minute. */
    public static final Cue FINAL_MINUTE_SONG = cue("final-minute-song", Size.SONG, 0, false, 320, 0.39f,
        "lead 0:9 10:12 20:9 30:12 40:9 50:14 60:9 70:14 80:12 90:16 100:12 110:16 120:12 130:18 140:12 150:18",
        "lead 160:14 170:19 180:14 190:19 200:16 210:21 220:16 230:21 240:17 250:24 260:17 270:24 280:19 290:23 300:19 305:21 310:23",
        "low*0.8 0:9 10:9 20:9 30:9 40:7 50:7 60:7 70:7 80:9 90:9 100:9 110:9 120:6 130:6 140:6 150:6 160:7 170:7 180:7 190:7 200:9 210:9 220:9 230:9 240:5 250:5 260:5 270:5 280:7 290:7 300:7 310:7",
        "pad*0.6 5:12 15:16 25:12 35:16 45:11 55:14 65:11 75:14 85:12 95:16 105:12 115:16 125:9 135:12 145:9 155:12",
        "pad*0.6 165:11 175:14 185:11 195:14 205:12 215:16 225:12 235:16 245:9 255:12 265:9 275:12 285:11 295:14 305:11 315:14",
        "cow_bell*0.15 0/20:12 10/20:7",
        "hat*0.7 0/5",
        "kick*0.8 0/20",
        "snare*0.5 290 300 305 310 315");
    /** Sudden death or the last two. As tight as it gets, 200 beats a minute. */
    public static final Cue SUDDEN_DEATH_SONG = cue("sudden-death-song", Size.SONG, 0, false, 192, 0.3f,
        "lead 0:21 6:18 12:21 18:18 24:21 30:24 36:21 42:18 48:16 54:12 60:16 66:18 72:21 84:9",
        "lead 96:17 102:21 108:17 114:24 120:21 126:17 132:12 138:17 144:19 150:23 156:19 162:14 168:19 171:21 174:23 180:18",
        "low*0.9 0:9 6:9 12:6 18:9 24:9 30:9 36:6 42:9 48:9 54:9 60:6 66:9 72:9 78:9 84:6 90:9 96:5 102:5 108:4 114:5 120:5 126:5 132:4 138:5 144:7 150:7 156:6 162:7 168:7 174:7 180:6 186:6",
        "pad*0.5 0:9+12 24:9+16 48:9+12 72:9+16 96:9+12 120:9+17 144:11+14 168:11+18",
        "kick*0.9 0/6",
        "snare*0.7 6/12 183 189",
        "hat*0.6 3/6");
    /** The podium, the prizes and the walk of the winners. A proud march, 120 beats a minute. */
    public static final Cue PODIUM_SONG = cue("podium-song", Size.SONG, 0, false, 640, 0.46f,
        "horn*0.8 0:12 15:12 20:16 30:19 40:24 70:19 80:21 95:21 100:24 110:21 120:19",
        "horn*0.8 160:21 175:19 180:16 190:12 200:14 215:16 220:17 230:21 240:19 260:14 280:23 300:19",
        "horn*0.8 320:12 335:12 340:16 350:19 360:24 390:21 400:21 415:21 420:24 430:21 440:23 460:19",
        "horn*0.8 480:21 495:17 500:14 510:17 520:19 535:14 540:19 550:23 560:24 600:24",
        "lead*0.5 0:12 10:16 20:12 30:16 40:12 50:16 60:12 70:16 80:12 90:17 100:12 110:17 120:12 130:16 140:12 150:16",
        "lead*0.5 160:16 170:21 180:16 190:21 200:14 210:17 220:14 230:17 240:14 250:19 260:14 270:19 280:14 290:19 300:14 310:19",
        "lead*0.5 320:12 330:16 340:12 350:16 360:12 370:16 380:12 390:16 400:12 410:17 420:12 430:17 440:16 450:19 460:16 470:19",
        "lead*0.5 480:14 490:17 500:14 510:17 520:14 530:19 540:14 550:19 560:12 570:16 580:12 590:16 600:12 610:16 620:12 630:16",
        "pad*0.7 10:7 10:12 30:7 30:16 50:7 50:12 70:7 70:16 90:9 90:12 110:9 110:17 130:7 130:12 150:7 150:16",
        "pad*0.7 170:12 170:16 190:12 190:21 210:9 210:14 230:9 230:17 250:11 250:14 270:11 270:19 290:11 290:14 310:11 310:19",
        "pad*0.7 330:7 330:12 350:7 350:16 370:7 370:12 390:7 390:16 410:9 410:12 430:9 430:17 450:11 450:16 470:11 470:19",
        "pad*0.7 490:9 490:14 510:9 510:17 530:11 530:14 550:11 550:19 570:7 570:12 590:7 590:16 610:7 610:12 630:7 630:16",
        "low*0.9 0:12 20:7 40:12 60:7 80:5 100:12 120:12 140:7",
        "low*0.9 160:9 180:16 200:14 220:7 240:7 260:14 280:7 300:14",
        "low*0.9 320:12 340:7 360:12 380:7 400:5 420:12 440:4 460:11",
        "low*0.9 480:14 500:7 520:7 540:14 560:12 580:7 600:12 620:7",
        "kick*0.7 0/20",
        "snare*0.5 10/20 15/40 35/40",
        "top*0.6 135:19 140:24 575:12 580:16 585:19 590:24");

    /** Every cue, in the order of the library. */
    public static Collection<Cue> all() {
        return Collections.unmodifiableCollection(BY_NAME.values());
    }

    /** The cue with this name, such as "level-up", or null. */
    public static Cue byName(String name) {
        return BY_NAME.get(name);
    }

    static {
        String links = """
            broadcast=announcement no-permission=denied players-only=denied wrong-world=denied cooldown=not-yet done=success
            nothing-changed=nothing loading=none too-fast=not-yet delayed=not-yet feature-disabled=locked maintenance=warning
            locked=locked closed-by-reload=none reloaded=saved update-none=nothing config-outdated=warning data-failed=error
            import-started=none import-done=finished export-done=finished backup-done=finished backup-failed=error maintenance-on=warning
            maintenance-off=saved server-tps=info server-memory=info ping=info ping-of=info server-slow=warning
            confirm=ask confirm-expired=request-expired toggle-on=toggle-on toggle-off=toggle-off toggle-already-on=nothing toggle-already-off=nothing
            setting-changed=saved saved=saved created=saved renamed=saved deleted=deleted deleted-undo=deleted
            removed-one=deleted removed-other=deleted bulk-confirm=ask bulk-done=finished undone=undone nothing-to-undo=nothing
            unsaved=ask request-received=request request-sent=request-sent request-expired=request-expired request-declined=request-declined teleport-wait=teleport-wait
            teleport-cancelled=teleport-cancelled teleported=teleport home-set=saved homes-empty=nothing warp-set=saved teleport-unsafe=ask
            back-none=nothing claim-created=claimed claim-removed=saved claim-denied=denied claim-free=region-leave claim-expiring=warning
            trust-added=saved trust-removed=saved owner-only=denied world-entered=region-enter world-closed=denied world-resets=warning
            gamemode-set=saved gamemode-set-for=saved bought=bought cant-afford=cant-afford inventory-full=full-bag balance=info
            paid=coin payment-received=payment sold=sold refunded=payment auction-listed=saved auction-outbid=outbid
            auction-bid-low=cant-afford auction-won=auction-won auction-sold=sold auction-unsold=nothing kit-received=gift kit-cooldown=not-yet
            kit-ready=daily-ready item-received=drop-common item-bound=saved item-soulbound=denied item-low=item-low item-broken=item-broken
            item-repaired=repaired item-locked=locked tier-required=denied tier-upgraded=upgraded rank-changed=rank-up rank-set=saved
            rank-expired=buff-over rank-required=denied queue-joined=queue-join queue-bar=none queue-left=queue-leave waiting-bar=none
            game-need-one=none game-need-other=none team-joined=team-joined spectating=spectate round-started=round-start round-ended=phase
            eliminated=player-out eliminated-you=eliminated game-won=win game-draw=draw map-vote=vote map-chosen=vote-done
            combat-started=combat-on combat-ended=combat-off skill-up=skill-up skill-max=milestone skill-points=none skill-unlocked=skill-up
            party-created=party-join party-joined=party-join party-left=party-leave party-kicked=party-leave party-leader=party-leader party-disbanded=party-disbanded
            guild-joined=party-join guild-left=party-leave guild-kicked=party-leave guild-role=party-leader guild-disbanded=party-disbanded guild-deposit=sold
            pet-called=pet-called pet-dismissed=pet-dismissed pet-not-yours=denied pet-died=pet-died mail-new-one=mail mail-new-other=mail
            mail-sent=message-sent mail-empty=nothing vote-reminder=tip store-thanks=bought afk-on=afk afk-off=afk-back
            afk-notice=none afk-warning=restart-soon list-empty=nothing menu-back=back menu-page-other=page-next menu-order=sort
            menu-search=search menu-empty=nothing menu-status-open=none menu-status-wait=none menu-selected=select menu-locked=locked
            ability-slot-ready=ability-ready ability-slot-wait=not-yet ability-cooldown=not-yet ability-ready=ability-ready ability-interrupted=interrupted ability-no-mana=no-mana
            ability-reloading=reload-step ability-combo=combo announce-restart=restart-soon announce-restart-off=lifted announce-maintenance=announcement announce-event-soon=event-soon
            announce-event-on=event-start announce-event-over=event-end announce-vote-goal=cheer announce-sale=announcement announce-store-goal=announcement vote-thanks=payday
            tip=tip news-hint=info news-off=saved channel-chat=channel channel-chat-ranked=channel direct-from=message
            direct-to=message-sent mention=mention channel-switched=saved channel-switched-global=saved channel-empty=nothing channel-closed=denied
            hit-normal=hit hit-critical=crit hit-element=hit hit-heal=heal hit-shield=hit-blocked hit-miss=hit-missed
            hit-blocked=hit-blocked hit-immune=hit-immune hit-xp=xp hit-coins=coin usage-argument=none countdown-chat=time-mark
            countdown-bar=none countdown-go=go countdown-paused=unready countdown-resumed=ready countdown-cancelled=cancelled restart-bar=none
            teleport-bar=none kick-kicked=none kick-banned=none kick-tempbanned=none kick-full=none kick-maintenance=none
            kick-restart=none kick-whitelist=none kick-version=none kick-timeout=none kick-duplicate=none kick-idle=none
            kick-error=none form-save=submit form-cancel=back form-search-title=search gear-set-active=none gear-ability-cost=none
            gear-requirement-met=none gear-requirement-unmet=none gear-broken=none join-friend=friend-join server-moved=info welcome-new=first-join
            welcome-back=welcome welcome-start=tip welcome-away=none vanish-on=saved vanish-off=saved kill-first=first-blood
            kill-final=final-two kill-streak=streak kill-streak-ended=streak-ended kill-team-out=team-out death-you=death death-place=none
            board-loading=none mute-notice=punished mute-notice-permanent=punished warn-notice=punished removed-notice=punished ban-notice=none
            jail-notice=punished mute-blocked=denied mute-over=lifted punish-lifted=lifted filter-blocked=denied freeze-notice=punished
            freeze-over=lifted report-sent=report-sent report-done=info staff-report=staff-report staff-report-taken=info staff-flag=staff-alert
            history-empty=nothing npc-line=npc-talk npc-reply-old=nothing npc-dialog-title=npc-choice quest-new=quest-new quest-next=quest-step
            quest-turn-in=quest-ready quest-complete=quest-complete quest-failed=quest-failed quest-dropped=deleted quest-daily-ready=daily-ready quest-complete-title=quest-complete
            request-party=request request-guild=request request-trade=request request-teleport=request request-teleport-here=request request-duel=request
            request-accepted=request-accepted request-you-declined=cancel request-reminder=mention request-cancelled=cancel request-cancelled-by=request-declined request-gone=request-expired
            request-unavailable=request-declined request-none=nothing request-several=request results-win-title=win results-lose-title=lose results-item=none
            results-item-common=none results-duplicate=none results-mailed=mail results-best=personal-best results-level-title=level-up results-level=level-up
            results-unlocked=none results-daily=gift results-crate=crate-open results-crate-everyone=gift results-milestone=milestone motd-full=none
            motd-maintenance=none motd-private=none motd-version=none shop-missing=cant-afford shop-sold-out=none reward-claimed=daily-claimed
            reward-unlocks=locked advancement-made=secret advancement-challenge=achievement waypoint-set=waypoint-set waypoint-removed=deleted waypoint-reached=arrived
            waypoint-shared=waypoint-set region-claim=region-enter region-own-claim=region-enter region-wilderness=region-leave region-safe=safe-zone region-pvp=danger-zone
            region-pvp-ahead=danger-zone region-town-title=discovery
            """;
        for (String link : links.trim().split("\\s+")) MESSAGES.put(link.substring(0, link.indexOf('=')), link.substring(link.indexOf('=') + 1));
    }

    /**
     * The cue for a line of messages.yml, or null when the line is silent. A key without a link of its own
     * takes the cue of the status glyph it starts with.
     */
    public static Cue forMessage(String key, String line) {
        String linked = MESSAGES.get(key);
        if (linked != null) return linked.equals("none") ? null : BY_NAME.get(linked);
        int first = line.length();
        Cue cue = null;
        String glyphs = "✔ℹ⚠✘";
        Cue[] cues = {SUCCESS, INFO, WARNING, ERROR};
        for (int i = 0; i < cues.length; i++) {
            int at = line.indexOf(glyphs.charAt(i));
            if (at >= 0 && at < first) {
                first = at;
                cue = cues[i];
            }
        }
        return cue;
    }

    /** One sound to send now. {@code source} is the slider it follows: ui, master, record or block. */
    public record Shot(String event, String source, float volume, float pitch) {}

    static Shot shot(Note note, Cue cue, Voice voice, int step, String source, float level) {
        String instrument = voice.instruments.get(note.part());
        Float own = voice.levels.get(note.part());
        if (instrument == null && PLAIN.containsKey(note.part())) {
            instrument = note.part();
            own = PLAIN.get(note.part());
        }
        String event = instrument == null ? note.part() : "block.note_block." + instrument;
        float volume = Math.min(1f, (own == null ? 1f : own) * note.volume() * cue.volume()) * level;
        float pitch = note.note() < 0 ? note.pitch() : (float) Math.pow(2, (climb(note.note(), step) - 12) / 12.0);
        return new Shot(event, source, volume, pitch);
    }

    private static int climb(int note, int step) {
        for (int i = 0; step > 0 && i < LADDER.length; i++) {
            if (LADDER[i] == note) return LADDER[Math.min(i + step, LADDER.length - 1)];
        }
        return note;
    }

    /** One cue on its way: which note comes next. */
    static final class Run {
        final Cue cue;
        final int step;
        int tick;
        int next;

        Run(Cue cue, int step) {
            this.cue = cue;
            this.step = Math.max(0, Math.min(step, cue.climb()));
        }

        /** Sends the notes of this tick. Returns false after the last one. */
        boolean tick(Voice voice, String source, float level, Consumer<Shot> out) {
            List<Note> notes = cue.notes();
            for (; next < notes.size() && notes.get(next).tick() <= tick; next++) {
                if (level > 0f) out.accept(shot(notes.get(next), cue, voice, step, source, level));
            }
            tick++;
            if (cue.size() == Size.SONG && tick >= cue.length()) {
                tick = 0;
                next = 0;
            }
            return next < notes.size();
        }
    }

    /**
     * Everything one listener hears, in three lanes: taps, moments and a song. One cue plays in each lane at a time.
     * A tap replaces the tap before it. A moment replaces one of the same size or smaller, and an urgent one replaces
     * all but a fanfare. A song gets quiet under a sting and silent under a fanfare.
     */
    public static final class Deck {
        private final Voice voice;
        private final Consumer<Shot> out;
        private float sounds = 1f;
        private float music = 1f;
        private Run tap;
        private Run moment;
        private Run song;
        private List<Cue> after = List.of();
        private int hush;
        private int rest;

        public Deck(Voice voice, Consumer<Shot> out) {
            this.voice = voice;
            this.out = out;
        }

        /** The listener's own levels, from 0 (off) to 1. */
        public void levels(float sounds, float music) {
            this.sounds = sounds;
            this.music = music;
        }

        float level(Cue cue) {
            return cue.size() == Size.SONG ? music : sounds;
        }

        public boolean play(Cue cue) {
            return play(cue, 0);
        }

        /** Starts a cue now. {@code step} is how many times it happened in a row before. Returns false if something bigger is playing. */
        public boolean play(Cue cue, int step) {
            if (cue.size() == Size.SONG) {
                if (song == null || song.cue != cue) song = new Run(cue, 0);
                return true;
            }
            Run run = new Run(cue, step);
            if (cue.size() == Size.TAP) {
                tap = run.tick(voice, "ui", sounds, out) ? run : null;
                return true;
            }
            if (moment != null && cue.rank() < moment.cue.rank()) return false;
            after = List.of();
            start(run);
            return true;
        }

        /** Plays cues one after another, such as a crate and then what was in it. */
        public boolean playInOrder(Cue... cues) {
            if (!play(cues[0], 0)) return false;
            after = List.of(cues).subList(1, cues.length);
            return true;
        }

        public void stopSong() {
            song = null;
        }

        public boolean isIdle() {
            return tap == null && moment == null && song == null && hush == 0 && after.isEmpty();
        }

        /** Call it once a tick, at the start of the tick. */
        public void tick() {
            if (tap != null && !tap.tick(voice, "ui", sounds, out)) tap = null;
            if (moment != null) {
                if (!moment.tick(voice, "master", sounds, out)) finish();
            } else if (!after.isEmpty() && --rest <= 0) {
                Cue next = after.get(0);
                after = after.subList(1, after.size());
                start(new Run(next, 0));
            }
            if (moment != null && moment.cue.size().ordinal() >= Size.STING.ordinal()) hush = moment.cue.size() == Size.FANFARE ? 30 : 10;
            else if (hush > 0) hush--;
            if (song != null) song.tick(voice, "record", hush == 0 ? music : hush > 10 ? 0f : music * 0.4f, out);
        }

        private void start(Run run) {
            moment = run;
            if (!run.tick(voice, "master", sounds, out)) finish();
        }

        private void finish() {
            moment = null;
            rest = 3; // a breath before the next cue in order
        }
    }
}
