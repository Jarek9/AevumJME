package pl.aevum.audio;

import com.jme3.audio.Listener;
import java.util.ArrayList;
import java.util.List;
import pl.aevum.sim.Simulation.Season;

/**
 * Everything that is heard: the music, the land and whatever happens in it.
 *
 * Nothing is read from a file. The voices ({@link Sfx}), the beds of the land
 * ({@link Ambience}) and the music ({@link Music}) are worked out at start-up
 * in the background and played by OpenAL. What the land sounds like just now
 * is told by {@code render.Hearing}; what has happened comes in by name
 * through {@link #stinger}.
 */
public final class Soundscape {

    private static final class Due {
        final Sfx.Cue cue;
        final float gain, pan;
        float wait;

        Due(Sfx.Cue cue, float gain, float pan, float wait) {
            this.cue = cue;
            this.gain = gain;
            this.pan = pan;
            this.wait = wait;
        }
    }

    private final Ambience ambience = new Ambience();
    private final List<Due> due = new ArrayList<>();
    private Soundtrack music;
    private double volume = 0.20, tunes = 1.0;
    private boolean title;
    private float heat, heed, high = 1f;
    private Season season = Season.SPRING;
    private float falling;
    /** When each kind of news was last told. */
    private final java.util.Map<String, Long> said = new java.util.HashMap<>();
    private boolean snowy;

    /** @param ear the one in the middle of the view, or null where nothing can be placed about it */
    public void start(Listener ear) {
        Sfx.setListener(ear);
        setVolume(volume);
        music = new Soundtrack();
        Sfx.warm();
        Ambience.prepare();
        Soundtrack.play(title ? Soundtrack.Mood.TITLE : Soundtrack.Mood.LAND);
    }

    public void stop() {
        due.clear();
        ambience.stop();
        if (music != null) {
            music.stop();
            music = null;
        }
        Sfx.setListener(null);
        Sfx.dispose();
    }

    /** @param v 0 nothing .. 0.5 as loud as it goes; 0.2 is what the game starts with */
    public void setVolume(double v) {
        volume = Math.max(0.0, Math.min(0.5, v));
        // The ear hears halves, not differences: the first steps do as much as the last.
        float loud = (float) Math.sqrt(volume / 0.5);
        Sfx.setVolume(loud);
        Soundtrack.setVolume(loud * 0.85f * (float) tunes);
    }

    /** How loud the music is against all the rest: 0 none, 1 as it was meant. */
    public void setMusic(double v) {
        tunes = Math.max(0.0, Math.min(1.5, v));
        setVolume(volume);
    }

    public void setMuted(boolean m) {
        Sfx.setMuted(m);
    }

    public boolean isMuted() {
        return Sfx.isMuted();
    }

    /** Over the title there is its own music, and of the land only the wind. */
    public void setTitleMode(boolean on) {
        title = on;
        heat = heed = 0f;
        Soundtrack.play(on ? Soundtrack.Mood.TITLE : Soundtrack.Mood.LAND);
    }

    public boolean isTitleMode() {
        return title;
    }

    // ------------------------------------------------------- what the land tells

    /** The beds of the land, for whoever looks it over. */
    public Ambience ambience() {
        return ambience;
    }

    /** @param falling how hard it rains, or snows where {@code snowy}, 0..1 */
    public void weather(Season season, float falling, boolean snowy) {
        this.season = season;
        this.falling = falling;
        this.snowy = snowy;
    }

    public void night(float night, float dawn) {
        ambience.setHour(night, dawn);
        Soundtrack.setNight(night);
    }

    /** A fight is seen, as near as this, 0..1. */
    public void fight(float near) {
        heat = Math.min(1f, Math.max(heat, 0.30f) + 0.10f * near);
    }

    /** How near danger is, 0..1: men gathering, a village that fears for itself. */
    public void threat(float much) {
        heed = much;
    }

    public void update(float tpf) {
        if (music == null) {
            return;
        }
        for (int i = due.size() - 1; i >= 0; i--) {
            Due d = due.get(i);
            d.wait -= tpf;
            if (d.wait <= 0f) {
                due.remove(i);
                Sfx.play(d.cue, d.gain, d.pan);
            }
        }
        heat = Math.max(0f, heat - tpf * 0.07f);
        ambience.setBattle(title ? 0f : heat);
        high += ((title ? 1f : 0f) - high) * Math.min(1f, tpf * 1.2f);
        ambience.setAltitude(high < 0.01f ? 0f : high);
        if (!title) {
            Soundtrack.setSeason(season);
            Soundtrack.setIntensity(heat);
            Soundtrack.setThreat(Math.max(heed, heat * 0.5f));
        }
        ambience.update(tpf, !title, season, falling, snowy);
        music.update(tpf);
        Sfx.update(tpf);
    }

    /** A flash was seen: its thunder comes after it, the later the farther off it was. @param far 0 overhead .. 1 at the edge of hearing */
    public void thunder(float far, float pan) {
        if (!title) {
            play(far < 0.3f ? Sfx.Cue.THUNDER : Sfx.Cue.THUNDER_FAR, 1f - 0.55f * far, pan, 0.25f + 5.5f * far);
        }
    }

    // ------------------------------------------------------------ what happened

    private void play(Sfx.Cue cue, float gain) {
        play(cue, gain, 0f, 0f);
    }

    private void play(Sfx.Cue cue, float gain, float wait) {
        play(cue, gain, 0f, wait);
    }

    private void play(Sfx.Cue cue, float gain, float pan, float wait) {
        if (due.size() < 40) {
            due.add(new Due(cue, gain, pan, wait));
        }
    }

    /** Something has happened that is to be heard wherever one looks. Names nobody knows are passed over. */
    public void stinger(String type) {
        // Five villages that come of age in the same moment are one piece of news, not five choirs.
        long now = System.nanoTime() / 1_000_000L;
        Long was = said.get(type);
        if (was != null && now - was < ("clash".equals(type) || "death".equals(type) || "banditpulse".equals(type) ? 120
                : "meteor".equals(type) || "impact".equals(type) ? 600 : 2500)) {
            return;
        }
        said.put(type, now);
        switch (type) {
            case "war" -> {
                play(Sfx.Cue.HORN, 0.9f, -0.3f, 0f);
                play(Sfx.Cue.HORN, 0.6f, 0.4f, 1.3f);
                heat = Math.max(heat, 0.45f);
            }
            case "raid" -> {
                play(Sfx.Cue.HORN, 0.7f);
                for (int i = 0; i < 4; i++) {
                    play(Sfx.Cue.BELL, 0.8f, 0.3f, 0.8f + i * 0.62f);
                }
                heat = Math.max(heat, 0.40f);
            }
            case "repel" -> {
                play(Sfx.Cue.CAPTURE, 0.8f);
                play(Sfx.Cue.CHEER, 0.5f, 0.5f);
            }
            case "bandit" -> {
                play(Sfx.Cue.RAVEN, 1f, -0.4f, 0f);
                play(Sfx.Cue.DRAWN, 1f, 0.2f, 0.7f);
                play(Sfx.Cue.HEART, 1f, 1.1f);
            }
            case "banditpulse" ->
                play(Sfx.Cue.HEART, 1f);
            case "wolfraid" -> {
                play(Sfx.Cue.HOWL, 1f, -0.5f, 0f);
                play(Sfx.Cue.BLEAT, 1f, 0.3f, 0.9f);
                play(Sfx.Cue.HOOVES, 0.9f, 0.3f, 1.1f);
            }
            case "clash" -> {
                // The blows themselves are heard where they are seen to land.
                fight(0.3f);
                play(Sfx.Cue.CLASH, 0.22f);
            }
            case "death" ->
                play(Sfx.Cue.DEATH, 0.40f);
            case "season0" -> {
                play(Sfx.Cue.GROWTH, 0.55f);
                play(Sfx.Cue.CHIRP, 0.8f, -0.4f, 1.2f);
                play(Sfx.Cue.LARK, 0.8f, 0.4f, 2.0f);
            }
            case "season1" -> {
                play(Sfx.Cue.LARK, 1f, 0.3f, 0f);
                play(Sfx.Cue.BELL, 0.25f, -0.3f, 0.6f);
            }
            case "season2" -> {
                play(Sfx.Cue.GUST, 0.8f);
                play(Sfx.Cue.STAG, 0.6f, 0.5f, 1.4f);
            }
            case "season3" -> {
                play(Sfx.Cue.GUST, 1f);
                play(Sfx.Cue.RAVEN, 0.7f, -0.4f, 1.6f);
            }
            case "coldsnap" -> {
                play(Sfx.Cue.GUST, 1f);
                play(Sfx.Cue.HOWL, 0.7f, 0.5f, 1.2f);
            }
            case "fortify" -> {
                play(Sfx.Cue.LOGS, 1f, -0.2f, 0f);
                play(Sfx.Cue.HAMMER, 0.9f, 0.2f, 0.5f);
                play(Sfx.Cue.HAMMER, 0.7f, -0.3f, 1.6f);
            }
            case "caravan" -> {
                for (int i = 0; i < 5; i++) {
                    play(Sfx.Cue.MULE_BELL, 1f, -0.5f + i * 0.2f, i * 0.42f);
                }
                play(Sfx.Cue.TROT, 0.7f, -0.3f, 0.2f);
                play(Sfx.Cue.CART, 1f, 0f, 0.9f);
            }
            case "sage" -> {
                play(Sfx.Cue.PIPE, 1f, 0.2f, 0f);
                play(Sfx.Cue.BELL, 0.30f, -0.2f, 1.2f);
            }
            case "migrate" -> {
                play(Sfx.Cue.CART, 1f, -0.3f, 0f);
                play(Sfx.Cue.MULE_BELL, 1f, 0.1f, 0.4f);
                play(Sfx.Cue.MULE_BELL, 0.8f, 0.2f, 1.0f);
            }
            case "trade" ->
                play(Sfx.Cue.TRADE, 1f);
            case "ally" -> {
                play(Sfx.Cue.CAPTURE, 0.8f);
                play(Sfx.Cue.CHEER, 0.5f, 0.8f);
            }
            case "peace" -> {
                play(Sfx.Cue.BELL, 0.5f, -0.3f, 0f);
                play(Sfx.Cue.BELL, 0.4f, 0.3f, 1.0f);
                play(Sfx.Cue.COO, 0.8f, 0.4f, 1.9f);
                heat *= 0.4f;
            }
            case "colony" -> {
                play(Sfx.Cue.CAPTURE, 0.7f);
                play(Sfx.Cue.HAMMER, 0.5f, 0.4f, 1.2f);
            }
            case "festival" -> {
                play(Sfx.Cue.CHEER, 0.8f);
                play(Sfx.Cue.BELL, 0.35f, 0.3f, 0.3f);
                play(Sfx.Cue.PIPE, 1f, -0.3f, 1.0f);
            }
            case "fireworks" -> {
                // The rockets are heard as they burst; see render.Hearing.
                play(Sfx.Cue.CHEER, 0.9f);
                play(Sfx.Cue.CHEER, 0.6f, 2.6f);
            }
            case "bless" ->
                play(Sfx.Cue.GRACE, 1f);
            case "bloom" ->
                play(Sfx.Cue.GROWTH, 1f);
            case "quake" ->
                play(Sfx.Cue.QUAKE, 1f);
            case "tornado" -> {
                // It comes, howls and goes by: wind upon wind, with a low roar under it.
                play(Sfx.Cue.QUAKE, 0.5f);
                for (int i = 0; i < 6; i++) {
                    play(Sfx.Cue.GUST, 1f - 0.08f * i, (i % 2 == 0 ? -0.5f : 0.5f), i * 1.3f);
                }
            }
            case "meteor" ->
                play(Sfx.Cue.METEOR, 1f);
            case "impact" -> {
                play(Sfx.Cue.THUNDER, 0.8f);
                play(Sfx.Cue.QUAKE, 1f);
            }
            case "bolt" ->
                play(Sfx.Cue.THUNDER, 1f);
            case "fire" -> {
                play(Sfx.Cue.HISS, 0.8f);
                play(Sfx.Cue.FIRE, 1f, 0.1f);
                play(Sfx.Cue.FIRE, 0.7f, 0.9f);
            }
            case "plague" -> {
                play(Sfx.Cue.PLAGUE, 1f);
                play(Sfx.Cue.RAVEN, 0.7f, 0.5f, 2.4f);
            }
            case "quarantine" -> {
                play(Sfx.Cue.CLAPPER, 1f, -0.2f, 0f);
                play(Sfx.Cue.BELL, 0.5f, 0.2f, 0.9f);
            }
            case "extinct" -> {
                for (int i = 0; i < 3; i++) {
                    play(Sfx.Cue.BELL, 0.55f - i * 0.12f, 0f, i * 1.8f);
                }
                Soundtrack.lament();
            }
            case "defeat" -> {
                play(Sfx.Cue.DIRGE, 1f);
                Soundtrack.lament();
            }
            case "monument" -> {
                play(Sfx.Cue.CHEER, 0.7f);
                play(Sfx.Cue.BELL, 0.5f, -0.3f, 0.2f);
                Soundtrack.triumph();
            }
            case "victory" -> {
                play(Sfx.Cue.FANFARE, 1f);
                play(Sfx.Cue.CHEER, 0.8f, 1.0f);
                Soundtrack.triumph();
            }
            case "achievement" ->
                play(Sfx.Cue.CAPTURE, 0.7f);
            case "scenario_unlock" ->
                play(Sfx.Cue.FANFARE, 0.7f);
            default -> {
            }
        }
    }
}
