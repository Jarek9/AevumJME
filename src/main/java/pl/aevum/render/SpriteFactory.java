package pl.aevum.render;

import pl.aevum.sim.Building;
import pl.aevum.sim.Flora;
import pl.aevum.sim.ResourceNode;
import pl.aevum.sim.Species;

import com.jme3.math.ColorRGBA;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import pl.aevum.npc.Npc;

/**
 * Proceduralne sylwetki 2D jako lekkie dane wierzcholkow (Shape) do scalania.
 * Wykorzystuje Wektoryzacje Metaballi do uzyskania organicznych kształtów
 * (drzewa, skały) bez używania zewnętrznych bibliotek czy plików graficznych.
 */
public final class SpriteFactory {

    private static final int ANIM_VARIANTS = 24;
    private static final int NPC_VARIANTS = 24;
    private static final int TREE_VARIANTS = 48;
    private static final int FLORA_VARIANTS = 16;
    private static final int ELLIPSE_SEG = 32; // Zwiększono dla idealnie gładkich okręgów
    private static final double LAYER_Z = 0.02;

    public static final class Shape {

        public final float[] xyz;
        public final float[] rgba;
        public final int[] idx;
        public final int vcount;

        Shape(float[] xyz, float[] rgba, int[] idx, int vcount) {
            this.xyz = xyz;
            this.rgba = rgba;
            this.idx = idx;
            this.vcount = vcount;
        }
    }

    /**
     * Rodziny animacji: wszystkie zadania NPC mapuja sie na jedna z siedmiu
     * poz.
     */
    public enum Pose {
        WALK, CARRY, CHOP, BUILD, TEND, FIGHT, REST, PILGRIM
    }

    private final Map<String, Shape> cache = new ConcurrentHashMap<>();

    public Shape npc(int group, boolean armed, boolean fisher, long s,
            Npc.Task task, boolean atWork, boolean carrying, int frame) {
        Pose p = poseFor(task, atWork, carrying);
        int sv = (int) Math.floorMod(s, 6);          // 6 typow sylwetki zamiast unikatu na osobe
        int f = frame & 3;
        return cache.computeIfAbsent("npc_" + group + "_" + armed + "_" + fisher + "_" + sv
                + "_" + p.ordinal() + "_" + f, k -> buildNpc(group, armed, fisher, sv * 7919L, p, f));
    }

    public Shape animal(Species sp, boolean adult, long seed, int frame) {
        int v = bucket(seed, ANIM_VARIANTS);
        return cache.computeIfAbsent("an_" + sp + "_" + adult + "_" + v + "_" + frame, k -> buildAnimal(sp, adult, vseed(v), frame));
    }

    public Shape animal(Species sp, boolean adult, long seed) {
        return animal(sp, adult, seed, 0);
    }

    public Shape tree(long seed, int frame, int season) {
        int v = bucket(seed, TREE_VARIANTS);
        return cache.computeIfAbsent("tr_" + v + "_" + frame + "_" + season,
                k -> buildTree(vseed(v), frame, season));
    }

    public Shape tree(long seed, int frame) {
        return tree(seed, frame, 1);
    }

    public Shape tree(long seed) {
        return tree(seed, 0, 1);
    }

    public Shape flora(Flora.Type type, long seed) {
        int v = bucket(seed, FLORA_VARIANTS);
        return cache.computeIfAbsent("fl_" + type + "_" + v, k -> buildFlora(type, vseed(v)));
    }

    public Shape building(Building.Type type, long seed, boolean finished, int frame, boolean ruined) {
        int v = bucket(seed, 32);
        return cache.computeIfAbsent("b_" + type + "_" + v + "_" + finished + "_" + frame + "_" + ruined,
                k -> buildBuilding(type, vseed(v), finished, frame, ruined));
    }

    public Shape building(Building.Type type, long seed, boolean finished, int frame) {
        return building(type, seed, finished, frame, false);
    }

    public Shape building(Building.Type type, long seed, boolean finished) {
        return building(type, seed, finished, 0, false);
    }

    public Shape crop(int growthBucket, boolean mature, int frame) {
        return cache.computeIfAbsent("c_" + growthBucket + "_" + mature + "_" + frame, k -> buildCrop(growthBucket, mature, frame));
    }

    public Shape crop(int growthBucket, boolean mature) {
        return crop(growthBucket, mature, 0);
    }

    public Shape mineral(ResourceNode.Type type, long seed) {
        int v = bucket(seed, 16);
        return cache.computeIfAbsent("min_" + type + "_" + v, k -> buildMineral(type, vseed(v)));
    }

    public Shape bee(int frame) {
        return bee(frame, 0);
    }

    /**
     * Czynnosc -> poza. atWork=false (w drodze) zawsze daje marsz.
     */
    public static Pose poseFor(Npc.Task t, boolean atWork, boolean carrying) {
        if (!atWork) {
            return carrying ? Pose.CARRY : Pose.WALK;
        }
        return switch (t) {
            case GATHER_WOOD, GATHER_MINERAL ->
                Pose.CHOP;
            case BUILD_HUT, BUILD_BONFIRE, BUILD_PEN, BUILD_HEALER, BUILD_WELL, BUILD_MILL, BUILD_BAKERY, BUILD_FORGE, BUILD_SHRINE, BUILD_LIBRARY, BUILD_MONUMENT, BUILD_WORKSHOP, BUILD_MARKET, BUILD_TOWNHALL, BUILD_TAVERN, FORTIFY, ARM, FORGE_ARM, MAKE_CLOTHES ->
                Pose.BUILD;
            case SOW, HARVEST, FORAGE, GATHER_HERB, FISH, TAME, NURTURE, MILL_GRAIN, BAKE, DOUSE ->
                Pose.TEND;
            case FIGHT, HUNT, RAID, MUSTER ->
                Pose.FIGHT;
            case REST, SOCIALIZE, WORSHIP, RELAX, HEAL, EAT, GRANARY_EAT, DRINK, WARM, WASH, PILGRIM, MOURN ->
                Pose.REST;
            default ->
                Pose.WALK;
        };
    }

    /**
     * dir8: kierunek lotu skwantowany do 8 rumbow (0 = +X, dalej co 45 stopni
     * CCW).
     */
    public Shape bee(int frame, int dir8) {
        int d = ((dir8 % 8) + 8) % 8;
        return cache.computeIfAbsent("bee_" + frame + "_" + d, k -> buildBee(frame, d));
    }

    public Shape fish(int frame) {
        return cache.computeIfAbsent("fish_" + frame, k -> buildFish(frame));
    }

    public Shape spark(int hue) {
        return cache.computeIfAbsent("spark_" + hue, k -> buildSpark(hue));
    }

    public Shape trader(int frame) {
        return cache.computeIfAbsent("trader_" + frame, k -> buildTrader(frame));
    }

    public Shape sage(int frame) {
        return cache.computeIfAbsent("sage_" + frame, k -> buildSage(frame));
    }

    public Shape bandit(int frame) {
        return cache.computeIfAbsent("bandit_" + frame, k -> buildBandit(frame));
    }

    public Shape caravan(int frame) {
        return cache.computeIfAbsent("caravan_" + frame, k -> buildCaravan(frame));
    }

    public Shape raindrop() {
        return cache.computeIfAbsent("raindrop", k -> buildRaindrop());
    }

    public Shape snowflake() {
        return cache.computeIfAbsent("snowflake", k -> buildSnowflake());
    }

    public Shape leaf(int v) {
        return cache.computeIfAbsent("leaf_" + v, k -> buildLeaf(v));
    }

    public Shape smoke(int f) {
        return cache.computeIfAbsent("smoke_" + f, k -> buildSmoke(f));
    }

    public Shape ash() {
        return cache.computeIfAbsent("ash", k -> buildAsh());
    }

    public Shape bird(int frame) {
        return cache.computeIfAbsent("bird_" + frame, k -> buildBird(frame));
    }

    public Shape flag(int group, int frame) {
        return cache.computeIfAbsent("flag_" + group + "_" + frame, k -> buildFlag(group, frame));
    }

    public Shape sickMarker() {
        return cache.computeIfAbsent("sick", k -> buildSickMarker());
    }

    public Shape crown() {
        return cache.computeIfAbsent("crown", k -> buildCrown());
    }

    // ---------- GENERATORY KSZTAŁTÓW ----------
    private Shape buildNpc(int group, boolean armed, boolean fisher, long s, Pose pose, int frame) {
        B b = new B();
        double u = 0.6 * (0.9 + 0.25 * rnd(s, 1));
        double bodyW = 0.4 + 0.12 * rnd(s, 2);
        double headR = 0.30 + 0.05 * rnd(s, 3);
        ColorRGBA cloth = hsb((group * 67 + 20) % 360, 0.85f, 0.75f);
        ColorRGBA clothDark = darker(cloth);
        ColorRGBA clothLight = lerp(cloth, new ColorRGBA(1f, 1f, 1f, 1f), 0.30f);
        ColorRGBA skin = lerp(new ColorRGBA(1.0f, 0.85f, 0.65f, 1f), new ColorRGBA(0.6f, 0.4f, 0.3f, 1f), (float) rnd(s, 6));
        ColorRGBA hair = hsb((int) (20 + 30 * rnd(s, 7)), 0.8f, 0.4f);
        ColorRGBA dark = new ColorRGBA(0.1f, 0.1f, 0.1f, 1f);
        ColorRGBA belt = new ColorRGBA(0.30f, 0.20f, 0.10f, 1f);
        ColorRGBA wood = new ColorRGBA(0.52f, 0.37f, 0.20f, 1f);
        ColorRGBA steel = new ColorRGBA(0.80f, 0.82f, 0.88f, 1f);

        // --- FAZA RUCHU: 0..1 w cyklu 4 klatek (trojkatna, zeby ruch wracal) ---
        double ph = frame / 4.0;
        double swing = Math.sin(ph * Math.PI * 2);          // -1..1
        double work = (frame == 0 ? 1.0 : frame == 1 ? 0.35 : frame == 2 ? 0.0 : 0.35);  // zamach -> uderzenie

        // --- POCHYLENIE TULOWIA I ROZKROK wg pozy ---
        double lean = switch (pose) {                        // przesuniecie gornej czesci w przod (+X)
            case CARRY ->
                0.10 * u;
            case TEND ->
                0.22 * u;
            case CHOP, BUILD ->
                0.08 * u;
            case FIGHT ->
                0.14 * u;
            default ->
                0;
        };
        double crouch = switch (pose) {                      // obnizenie calej sylwetki
            case TEND ->
                0.18 * u;
            case BUILD ->
                0.06 * u;
            case REST ->
                0.05 * u;
            default ->
                0;
        };
        double strideL, strideR;
        switch (pose) {
            case WALK -> {
                strideL = 0.05 * u * swing * 2;
                strideR = -strideL;
            }
            case CARRY -> {
                strideL = 0.03 * u * swing * 2;
                strideR = -strideL;
            }   // krotszy krok pod ciezarem
            case FIGHT -> {
                strideL = -0.10 * u;
                strideR = 0.16 * u;
            }               // wypad
            case CHOP, BUILD, TEND -> {
                strideL = -0.06 * u;
                strideR = 0.06 * u;
            }   // stopy w rozkroku
            default -> {
                strideL = -0.03 * u;
                strideR = 0.03 * u;
            }
        }

        // nogi + buty
        b.line(-0.18 * u, 0.0, -0.18 * u + strideL, 0.5 * u - crouch, 0.14 * u, dark);
        b.line(0.18 * u, 0.0, 0.18 * u + strideR, 0.5 * u - crouch, 0.14 * u, dark);
        b.ellipse(-0.20 * u + strideL, 0.03 * u, 0.11 * u, 0.05 * u, new ColorRGBA(0.06f, 0.06f, 0.07f, 1f));
        b.ellipse(0.20 * u + strideR, 0.03 * u, 0.11 * u, 0.05 * u, new ColorRGBA(0.06f, 0.06f, 0.07f, 1f));

        // tobol na plecach przy przenoszeniu
        if (pose == Pose.CARRY) {
            b.ellipseGrad(-bodyW * 1.15 * u + lean, 1.02 * u - crouch, 0.30 * u, 0.26 * u,
                    darker(wood), new ColorRGBA(0.68f, 0.55f, 0.32f, 1f));
            b.line(-bodyW * 0.9 * u + lean, 1.24 * u - crouch, bodyW * 0.5 * u + lean, 0.90 * u - crouch,
                    0.04 * u, belt);   // rzemien przez piers
        }

        // tunika: gradient + pas z klamra + jasny kolnierz (pochylona wg lean/crouch)
        b.rectGrad(-bodyW * u + lean, 0.45 * u - crouch, bodyW * 2 * u, 0.95 * u, clothDark, cloth);
        b.rect(-bodyW * u + lean, 0.74 * u - crouch, bodyW * 2 * u, 0.09 * u, belt);
        b.ellipse(lean, 0.785 * u - crouch, 0.05 * u, 0.05 * u, new ColorRGBA(0.85f, 0.72f, 0.30f, 1f));
        b.rect(-bodyW * 0.7 * u + lean, 1.30 * u - crouch, bodyW * 1.4 * u, 0.07 * u, clothLight);

        // --- DLONIE wg pozy (ramiona rysowane od barkow do dloni) ---
        double shY = 1.22 * u - crouch;
        double hxL, hyL, hxR, hyR;
        switch (pose) {
            case CHOP -> {                                    // zamach nad glowa -> ciecie w dol
                hxR = (0.50 + 0.42 * work) * u + lean;
                hyR = (0.70 + 1.35 * work) * u - crouch;
                hxL = (0.30 + 0.30 * work) * u + lean;
                hyL = (0.62 + 1.10 * work) * u - crouch;
            }
            case BUILD -> {                                   // mlotek: krotki lomot na wysokosci piersi
                hxR = (0.52 + 0.10 * work) * u + lean;
                hyR = (0.78 + 0.45 * work) * u - crouch;
                hxL = -(bodyW + 0.16) * u + lean;
                hyL = 0.60 * u - crouch;
            }
            case TEND -> {                                    // rece przy ziemi
                hxR = (0.38 + 0.06 * work) * u + lean;
                hyR = (0.16 + 0.10 * work) * u;
                hxL = (0.10 + 0.05 * work) * u + lean;
                hyL = (0.20 + 0.08 * work) * u;
            }
            case FIGHT -> {                                   // pchniecie do przodu
                hxR = (0.62 + 0.28 * (1 - work)) * u + lean;
                hyR = 0.88 * u - crouch;
                hxL = 0.10 * u + lean;
                hyL = 0.95 * u - crouch;
            }
            case CARRY -> {                                   // dlonie trzymaja pasy tobolu
                hxR = (bodyW * 0.55) * u + lean;
                hyR = 0.95 * u - crouch;
                hxL = -(bodyW * 0.55) * u + lean;
                hyL = 0.92 * u - crouch;
            }
            case REST -> {
                hxR = (bodyW + 0.14) * u;
                hyR = 0.60 * u - crouch;
                hxL = -(bodyW + 0.14) * u;
                hyL = 0.60 * u - crouch;
            }
            default -> {                                      // WALK: wymach ramion w przeciwfazie do nog
                hxR = (bodyW + 0.18) * u - 0.05 * u * swing;
                hyR = 0.62 * u;
                hxL = -(bodyW + 0.18) * u - 0.05 * u * swing;
                hyL = 0.62 * u;
            }
        }
        b.line(-bodyW * 0.9 * u + lean, shY, hxL, hyL, 0.12 * u, clothDark);
        b.line(bodyW * 0.9 * u + lean, shY, hxR, hyR, 0.12 * u, cloth);
        b.ellipse(hxL, hyL - 0.05 * u, 0.07 * u, 0.07 * u, skin);
        b.ellipse(hxR, hyR - 0.05 * u, 0.07 * u, 0.07 * u, skin);

        // glowa: uszy, cieniowana twarz, wlosy z losowa grzywka, oczy z bialkiem, usta
        double headCx = lean * 1.15;
        double headCy = 1.4 * u + headR * u * 0.9 - crouch;
        b.ellipse(headCx - headR * u * 0.92, headCy - headR * u * 0.05, 0.07 * u, 0.09 * u, skin);
        b.ellipse(headCx + headR * u * 0.92, headCy - headR * u * 0.05, 0.07 * u, 0.09 * u, skin);
        b.ellipseGrad(headCx, headCy, headR * u, headR * u, darker(skin), skin);
        b.arc(headCx, headCy + headR * u * 0.15, headR * u * 1.02, headR * u * 1.02, 0, Math.PI, hair);
        if (rnd(s, 11) < 0.5) {
            b.rect(headCx - headR * u * 0.85, headCy + headR * u * 0.30, headR * u * 0.55, headR * u * 0.28, hair);
        }
        ColorRGBA eyeW = new ColorRGBA(0.95f, 0.95f, 0.98f, 1f);
        b.ellipse(headCx - headR * 0.32 * u, headCy + 0.02 * u, headR * 0.13 * u, headR * 0.13 * u, eyeW);
        b.ellipse(headCx + headR * 0.32 * u, headCy + 0.02 * u, headR * 0.13 * u, headR * 0.13 * u, eyeW);
        b.ellipse(headCx - headR * 0.30 * u, headCy, headR * 0.07 * u, headR * 0.07 * u, dark);
        b.ellipse(headCx + headR * 0.30 * u, headCy, headR * 0.07 * u, headR * 0.07 * u, dark);
        b.line(headCx - headR * 0.18 * u, headCy - headR * u * 0.42, headCx + headR * 0.18 * u,
                headCy - headR * u * 0.42, 0.02 * u, new ColorRGBA(0.75f, 0.40f, 0.35f, 1f));

        // --- NARZEDZIE W PRAWEJ DLONI wg pozy ---
        switch (pose) {
            case CHOP -> {                                    // siekiera: trzonek + ostrze polksiezyc
                double axX = hxR + 0.34 * u, axY = hyR + (work > 0.5 ? 0.30 : -0.24) * u;
                b.line(hxR, hyR, axX, axY, 0.06 * u, wood);
                b.tri(axX, axY, axX - 0.16 * u, axY + 0.12 * u, axX - 0.02 * u, axY + 0.24 * u, steel);
                b.tri(axX, axY, axX - 0.16 * u, axY - 0.12 * u, axX - 0.02 * u, axY - 0.24 * u, steel);
            }
            case BUILD -> {                                   // mlotek
                b.line(hxR, hyR, hxR + 0.26 * u, hyR + 0.14 * u, 0.05 * u, wood);
                b.rect(hxR + 0.22 * u, hyR + 0.08 * u, 0.16 * u, 0.12 * u, steel);
            }
            case TEND -> {                                    // sierp - ale nie w rekach rybaka
                if (!(fisher && !armed)) {
                    b.arc(hxR + 0.10 * u, hyR + 0.02 * u, 0.20 * u, 0.20 * u, 0.2, 2.4, steel);
                    b.line(hxR, hyR, hxR + 0.08 * u, hyR - 0.10 * u, 0.05 * u, wood);
                }
            }
            default -> {
            }
        }
        if (fisher && !armed) {                               // WEDKA: znak rozpoznawczy rybaka w kazdej pozie
            ColorRGBA lineC = new ColorRGBA(0.88f, 0.88f, 0.93f, 1f);
            ColorRGBA cork = new ColorRGBA(0.95f, 0.30f, 0.25f, 1f);
            if (pose == Pose.TEND) {                          // lowi: wedzisko wyciagniete nad wode, splawik na zylce
                b.line(hxR, hyR, 1.02 * u, 2.05 * u, 0.055 * u, wood);
                b.line(1.02 * u, 2.05 * u, 1.16 * u, 1.05 * u, 0.02 * u, lineC);
                b.ellipse(1.16 * u, 1.00 * u, 0.06 * u, 0.09 * u, cork);
            } else {                                          // niesie na ramieniu, ukosem przez plecy
                double bx = -0.62 * u + lean, by = 0.30 * u - crouch;   // dolny koniec przy biodrze
                double ex = 0.58 * u + lean, ey = 1.92 * u - crouch;    // czubek nad barkiem
                b.line(bx, by, ex, ey, 0.05 * u, wood);
                b.line(ex, ey, ex + 0.16 * u, ey - 0.42 * u, 0.018 * u, lineC);   // zwisajaca zylka
                b.ellipse(ex + 0.17 * u, ey - 0.47 * u, 0.05 * u, 0.075 * u, cork);
            }
        }
        if (armed) {                                          // dzida: pion w marszu, pchniecie w walce
            double spX = pose == Pose.FIGHT ? hxR + 0.85 * u : hxR + 0.30 * u;
            double spY = pose == Pose.FIGHT ? hyR + 0.20 * u : hyR + 1.45 * u;
            b.line(hxR - 0.20 * u, hyR - (pose == Pose.FIGHT ? 0.06 : 0.35) * u, spX, spY, 0.07 * u,
                    new ColorRGBA(0.55f, 0.40f, 0.20f, 1f));
            b.line(hxR, hyR + 0.12 * u, hxR + 0.06 * u, hyR + 0.26 * u, 0.05 * u, belt);
            double bx = spX - hxR, by = spY - hyR, bl = Math.hypot(bx, by);
            b.tri(spX, spY, spX - bx / bl * 0.22 * u - by / bl * 0.10 * u,
                    spY - by / bl * 0.22 * u + bx / bl * 0.10 * u,
                    spX - bx / bl * 0.22 * u + by / bl * 0.10 * u,
                    spY - by / bl * 0.22 * u - bx / bl * 0.10 * u, steel);
        }
        return b.build();
    }

    private Shape buildAnimal(Species sp, boolean adult, long s, int frame) {
        B b = new B();
        double u = 0.85 + 0.3 * rnd(s, 1);
        ColorRGBA c = tint(sp.color, s);
        ColorRGBA d = darker(c);
        ColorRGBA lt = lerp(c, new ColorRGBA(1f, 1f, 1f, 1f), 0.30f);
        ColorRGBA eyeW = new ColorRGBA(0.95f, 0.95f, 0.98f, 1f);
        ColorRGBA pupil = new ColorRGBA(0.08f, 0.08f, 0.10f, 1f);

        double legSwing1 = frame == 1 ? 0.05 : (frame == 2 ? -0.05 : 0);
        double legSwing2 = frame == 2 ? 0.05 : (frame == 1 ? -0.05 : 0);

        switch (sp) {
            case HARE -> {
                double ear = 0.22 + 0.14 * rnd(s, 2);
                double hop = legSwing1 * 3.0;                  // przysiad-wyskok w rytmie klatek
                b.ellipse(0, 0.03 * u, 0.62 * u, 0.08 * u, new ColorRGBA(0f, 0f, 0f, 0.14f));   // cien
                // TYLNA LAPA SKOCZNA: udo + dluga stopa (sylwetka zajaca, nie kulka na patykach)
                b.ellipseRot(-0.30 * u, (0.34 + hop) * u, 0.28 * u, 0.20 * u, 0.35, d);
                b.line(-0.42 * u, (0.26 + hop) * u, -0.18 * u, (0.06 + hop * 0.4) * u, 0.11 * u, d);
                b.ellipseRot(-0.14 * u, (0.05 + hop * 0.4) * u, 0.17 * u, 0.06 * u, 0.12, darker(d));
                // PRZEDNIA LAPKA: krotka, przy piersi
                b.line(0.46 * u, (0.36 + hop * 0.6) * u, 0.52 * u, (0.08 + hop * 0.2) * u, 0.08 * u, d);
                b.ellipse(0.53 * u, (0.06 + hop * 0.2) * u, 0.09 * u, 0.05 * u, darker(d));
                // KORPUS: przykucniety, cieniowany, z jasnym brzuchem i faktura futra
                b.ellipseGrad(0, (0.48 + hop) * u, 0.78 * u, 0.42 * u, d, c);
                b.ellipse(0.08 * u, (0.30 + hop) * u, 0.48 * u, 0.17 * u, lt);
                for (int i = 0; i < 4; i++) {                   // kreski futra na grzbiecie
                    double fx = (-0.42 + i * 0.26) * u;
                    b.line(fx, (0.72 + hop) * u, fx + 0.12 * u, (0.62 + hop) * u, 0.02 * u, darker(d));
                }
                b.ellipse(-0.72 * u, (0.56 + hop) * u, 0.17 * u, 0.16 * u, new ColorRGBA(0.97f, 0.97f, 0.97f, 1f));  // pompon
                b.ellipse(-0.75 * u, (0.60 + hop) * u, 0.08 * u, 0.07 * u, new ColorRGBA(1f, 1f, 1f, 1f));
                // GLOWA + dlugie uszy (jedno lekko odchylone - zwierze nasluchuje)
                b.ellipseGrad(0.70 * u, (0.62 + hop) * u, 0.32 * u, 0.30 * u, d, c);
                b.ellipseRot(0.58 * u, (0.72 + ear + hop) * u, ear * u, 0.09 * u, 1.45, d);
                b.ellipseRot(0.84 * u, (0.70 + ear + hop) * u, ear * u, 0.09 * u, 1.25, d);
                b.ellipseRot(0.58 * u, (0.72 + ear + hop) * u, ear * 0.72 * u, 0.045 * u, 1.45,
                        new ColorRGBA(0.95f, 0.72f, 0.75f, 1f));
                b.ellipseRot(0.84 * u, (0.70 + ear + hop) * u, ear * 0.72 * u, 0.045 * u, 1.25,
                        new ColorRGBA(0.95f, 0.72f, 0.75f, 1f));
                b.ellipse(0.80 * u, (0.68 + hop) * u, 0.075 * u, 0.075 * u, eyeW);
                b.ellipse(0.81 * u, (0.67 + hop) * u, 0.045 * u, 0.045 * u, pupil);
                b.ellipse(0.79 * u, (0.70 + hop) * u, 0.018 * u, 0.018 * u, new ColorRGBA(1f, 1f, 1f, 1f));
                b.ellipse(0.99 * u, (0.57 + hop) * u, 0.05 * u, 0.04 * u, new ColorRGBA(0.92f, 0.52f, 0.56f, 1f));
                b.line(0.96 * u, (0.53 + hop) * u, 1.18 * u, (0.57 + hop) * u, 0.012 * u, new ColorRGBA(0.9f, 0.9f, 0.9f, 1f));
                b.line(0.96 * u, (0.50 + hop) * u, 1.17 * u, (0.46 + hop) * u, 0.012 * u, new ColorRGBA(0.9f, 0.9f, 0.9f, 1f));
            }
            case DEER -> {
                double legH = 0.4 + 0.12 * rnd(s, 2);
                b.line(-0.5 * u, 0, -0.5 * u + legSwing1, legH * u, 0.08 * u, d);
                b.line(-0.2 * u, 0, -0.2 * u + legSwing2, legH * u, 0.08 * u, d);
                b.line(0.3 * u, 0, 0.3 * u + legSwing2, legH * u, 0.08 * u, d);
                b.line(0.6 * u, 0, 0.6 * u + legSwing1, legH * u, 0.08 * u, d);
                b.ellipseGrad(0, (0.3 + legH) * u, 0.95 * u, 0.42 * u, d, c);
                b.ellipse(0, (0.16 + legH) * u, 0.60 * u, 0.18 * u, lt);       // jasny brzuch
                for (int i = 0; i < 5; i++) {                                   // cetki jelonka
                    double px = (rnd(s, 30 + i) - 0.5) * 1.3 * u;
                    double py = (0.34 + legH + (rnd(s, 40 + i) - 0.5) * 0.35) * u;
                    b.ellipse(px, py, 0.05 * u, 0.045 * u, lt);
                }
                b.ellipse(-0.92 * u, (0.42 + legH) * u, 0.10 * u, 0.15 * u, d); // ogonek
                b.ellipse(0.8 * u, (0.6 + legH) * u, 0.26 * u, 0.42 * u, c);
                b.tri(0.9 * u, (0.5 + legH) * u, 1.1 * u, (0.4 + legH) * u, 0.9 * u, (0.3 + legH) * u, d);
                b.ellipse(0.68 * u, (0.96 + legH) * u, 0.08 * u, 0.13 * u, d);  // ucho
                b.ellipse(0.68 * u, (0.96 + legH) * u, 0.04 * u, 0.08 * u, new ColorRGBA(0.9f, 0.72f, 0.7f, 1f));
                b.ellipse(0.86 * u, (0.70 + legH) * u, 0.06 * u, 0.06 * u, eyeW);
                b.ellipse(0.87 * u, (0.69 + legH) * u, 0.035 * u, 0.035 * u, pupil);
                b.ellipse(1.06 * u, (0.38 + legH) * u, 0.05 * u, 0.04 * u, pupil);   // nos
                if (adult) {
                    ColorRGBA ant = new ColorRGBA(0.9f, 0.75f, 0.5f, 1f);
                    double ah = 0.45 + 0.25 * rnd(s, 3);
                    b.line(0.85 * u, (0.95 + legH) * u, 1.05 * u, (0.95 + legH + ah) * u, 0.06 * u, ant);
                    b.line(0.85 * u, (0.95 + legH) * u, 0.70 * u, (0.95 + legH + ah) * u, 0.06 * u, ant);
                    b.line(0.97 * u, (0.95 + legH + ah * 0.55) * u, 1.16 * u, (0.95 + legH + ah * 0.85) * u, 0.045 * u, ant);  // odnogi
                    b.line(0.76 * u, (0.95 + legH + ah * 0.55) * u, 0.58 * u, (0.95 + legH + ah * 0.85) * u, 0.045 * u, ant);
                }
            }
            case SHEEP -> {
                ColorRGBA wool = new ColorRGBA(0.95f, 0.95f, 0.95f, 1f);
                ColorRGBA woolSh = new ColorRGBA(0.74f, 0.74f, 0.80f, 1f);
                ColorRGBA woolLt = new ColorRGBA(1f, 1f, 1f, 1f);
                ColorRGBA face = new ColorRGBA(0.16f, 0.15f, 0.17f, 1f);
                ColorRGBA faceLt = new ColorRGBA(0.30f, 0.28f, 0.30f, 1f);
                b.ellipse(0, 0.02 * u, 0.62 * u, 0.09 * u, new ColorRGBA(0f, 0f, 0f, 0.14f));   // cien
                // NOGI: cienkie, ciemne, z racicami
                b.line(-0.30 * u, 0.42 * u, -0.30 * u + legSwing1, 0.02 * u, 0.055 * u, faceLt);
                b.line(-0.10 * u, 0.42 * u, -0.10 * u + legSwing2, 0.02 * u, 0.055 * u, face);
                b.line(0.12 * u, 0.42 * u, 0.12 * u + legSwing1, 0.02 * u, 0.055 * u, face);
                b.line(0.32 * u, 0.42 * u, 0.32 * u + legSwing2, 0.02 * u, 0.055 * u, faceLt);
                b.ellipse(-0.30 * u + legSwing1, 0.02 * u, 0.05 * u, 0.03 * u, face);
                b.ellipse(0.32 * u + legSwing2, 0.02 * u, 0.05 * u, 0.03 * u, face);
                // BRYLA RUNA: jeden cieniowany korpus, dopiero na nim kedziory
                b.ellipseGrad(-0.05 * u, 0.60 * u, 0.62 * u, 0.40 * u, woolSh, wool);
                int puffs = 7 + (int) (rnd(s, 2) * 3);
                for (int i = 0; i < puffs; i++) {                                // kedziory po obwodzie
                    double a = Math.PI * (0.08 + 0.92 * i / (puffs - 1.0));
                    double px = -0.05 * u + Math.cos(a) * 0.58 * u;
                    double py = 0.60 * u + Math.sin(a) * 0.36 * u;
                    double pr = (0.17 + 0.07 * rnd(s, 20 + i)) * u;
                    b.ellipseGrad(px, py, pr, pr * 0.92, woolSh, wool);
                }
                for (int i = 0; i < 4; i++) {                                    // rozswietlone pukle (gora-lewo)
                    b.ellipse((-0.42 + 0.24 * i) * u, (0.86 - 0.04 * i) * u,
                            0.17 * u, 0.13 * u, woolLt);
                }
                b.ellipse(-0.55 * u, 0.44 * u, 0.13 * u, 0.11 * u, woolSh);      // zad
                b.ellipse(-0.62 * u, 0.52 * u, 0.07 * u, 0.09 * u, wool);        // ogonek
                // GLOWA: podluzny pysk, ucho, oko z blikiem, grzywka runa
                b.ellipseGrad(0.72 * u, 0.52 * u, 0.20 * u, 0.24 * u, face, faceLt);
                b.ellipse(0.86 * u, 0.42 * u, 0.13 * u, 0.10 * u, face);         // wydluzony pysk
                b.ellipse(0.96 * u, 0.40 * u, 0.035 * u, 0.028 * u, new ColorRGBA(0.45f, 0.35f, 0.38f, 1f));
                b.ellipseRot(0.60 * u, 0.66 * u, 0.13 * u, 0.055 * u, 0.5, face); // ucho odstajace
                b.ellipse(0.66 * u, 0.74 * u, 0.16 * u, 0.12 * u, wool);         // grzywka runa na czole
                b.ellipse(0.80 * u, 0.56 * u, 0.055 * u, 0.055 * u, eyeW);
                b.ellipse(0.81 * u, 0.555 * u, 0.030 * u, 0.030 * u, pupil);
                b.ellipse(0.79 * u, 0.575 * u, 0.014 * u, 0.014 * u, new ColorRGBA(1f, 1f, 1f, 1f));
            }
            case WOLF -> {
                b.line(-0.5 * u, 0.1 * u, -0.5 * u + legSwing2, -0.1 * u, 0.08 * u, d);
                b.line(0.5 * u, 0.1 * u, 0.5 * u + legSwing1, -0.1 * u, 0.08 * u, d);
                b.line(-0.95 * u, 0.45 * u, -1.45 * u + legSwing1, (0.6 + 0.3 * rnd(s, 4)) * u, 0.16 * u, c);
                b.ellipse(-1.40 * u + legSwing1, (0.62 + 0.3 * rnd(s, 4)) * u, 0.14 * u, 0.11 * u, d);   // kita ogona
                b.ellipseGrad(0, 0.45 * u, 0.95 * u, 0.4 * u, d, c);
                b.ellipse(0.1 * u, 0.30 * u, 0.55 * u, 0.18 * u, lt);            // jasna piers
                b.ellipse(0.65 * u, 0.6 * u, 0.3 * u, 0.3 * u, c);
                b.tri(1.1 * u, 0.5 * u, 1.45 * u, 0.55 * u, 1.1 * u, 0.35 * u, c);
                b.ellipse(1.06 * u, 0.44 * u, 0.16 * u, 0.09 * u, lt);           // jasna zuchwa
                b.ellipse(1.42 * u, 0.52 * u, 0.05 * u, 0.04 * u, pupil);        // nos
                b.tri(0.52 * u, 0.85 * u, 0.64 * u, 1.18 * u, 0.76 * u, 0.85 * u, d);   // dwoje uszu
                b.tri(0.74 * u, 0.85 * u, 0.86 * u, 1.12 * u, 0.98 * u, 0.85 * u, d);
                b.tri(0.58 * u, 0.87 * u, 0.64 * u, 1.06 * u, 0.70 * u, 0.87 * u, pupil);  // wnetrze ucha
                b.ellipse(0.74 * u, 0.66 * u, 0.06 * u, 0.06 * u, new ColorRGBA(0.95f, 0.72f, 0.20f, 1f));  // bursztynowe oko
                b.ellipse(0.75 * u, 0.655 * u, 0.028 * u, 0.028 * u, pupil);
            }
        }
        return b.build();
    }

    // Drzewa wykorzystują Wektoryzowane Metaballe (liściaste) lub ostre trójkąty (iglaste)
    private Shape buildTree(long s, int frame, int season) {   // season: 0 wiosna, 1 lato, 2 jesien, 3 zima
        B b = new B();
        ColorRGBA trunk = new ColorRGBA(0.45f, 0.30f, 0.15f, 1f);
        ColorRGBA snow = new ColorRGBA(0.95f, 0.96f, 1.0f, 1f);
        double trunkH = 0.8 + 0.7 * rnd(s, 1);
        double windSway = frame == 1 ? 0.05 : (frame == 2 ? -0.05 : 0);

        if (rnd(s, 42) < 0.5) {
            // IGLASTE: cieniowany pien z odziomkiem, warstwy z rozswietlona krawedzia, zima czapy sniegu
            b.rectGrad(-0.08, 0, 0.16, trunkH * 0.4, darker(trunk), trunk);
            b.tri(-0.08, 0, -0.20, 0, -0.08, 0.12, darker(trunk));
            b.tri(0.08, 0, 0.20, 0, 0.08, 0.12, trunk);

            int pineHue = (int) (110 + rnd(s, 4) * 30);
            if (season == 2) {
                pineHue -= 18;
            }
            ColorRGBA pine = hsb(pineHue, 0.85f, 0.40f);
            ColorRGBA pineDark = hsb(pineHue, 0.90f, 0.25f);
            ColorRGBA pineLight = season == 3 ? new ColorRGBA(0.90f, 0.93f, 0.97f, 1f) : hsb(pineHue, 0.75f, 0.55f);

            int layers = 3 + (int) (rnd(s, 2) * 2);
            double layerH = 0.5 + 0.2 * rnd(s, 8);
            double currY = trunkH * 0.3;
            double currW = 0.6 + 0.2 * rnd(s, 7);
            for (int i = 0; i < layers; i++) {
                double swayX = windSway * (i + 1) * 0.3;
                ColorRGBA cc = i % 2 == 0 ? pine : pineDark;
                if (i == layers - 1) {
                    cc = pineLight;
                }
                b.tri(-currW + swayX, currY, currW + swayX, currY, swayX, currY + layerH, cc);
                b.line(swayX, currY + layerH, currW * 0.85 + swayX, currY + layerH * 0.12,
                        0.035, lerp(cc, new ColorRGBA(1f, 1f, 1f, 1f), 0.25f));   // slonce na prawej krawedzi
                if (season == 3) {
                    b.ellipse(swayX, currY + layerH - 0.04, currW * 0.24, 0.055, snow);   // czapka sniegu
                }
                currY += layerH * 0.6;
                currW *= 0.7;
            }
        } else {
            // LISCIASTE: pien z kora i odziomkiem, kepy cieniowane, rozswietlenie, akcenty sezonowe
            b.rectGrad(-0.12, 0, 0.24, trunkH, darker(trunk), trunk);
            b.line(-0.04, 0.08, -0.04, trunkH * 0.8, 0.03, darker(trunk));   // rysa kory
            b.tri(-0.12, 0, -0.26, 0, -0.12, 0.16, darker(trunk));           // odziomki
            b.tri(0.12, 0, 0.26, 0, 0.12, 0.16, trunk);

            ColorRGBA leaf, leafDark, leafLight;
            switch (season) {
                case 0 -> {
                    int h = (int) (78 + rnd(s, 4) * 42);
                    leaf = hsb(h, 0.70f, 0.62f);
                    leafDark = hsb(h, 0.75f, 0.42f);
                    leafLight = hsb(h, 0.55f, 0.78f);
                }
                case 2 -> {
                    int h = (int) (8 + rnd(s, 4) * 38);
                    leaf = hsb(h, 0.88f, 0.60f);
                    leafDark = hsb(h, 0.92f, 0.40f);
                    leafLight = hsb(h + 8, 0.80f, 0.75f);
                }
                case 3 -> {
                    leaf = hsb(150, 0.15f, 0.38f);
                    leafDark = hsb(150, 0.20f, 0.26f);
                    leafLight = new ColorRGBA(0.93f, 0.95f, 1.0f, 1f);
                }
                default -> {
                    leaf = hsb((int) (60 + rnd(s, 4) * 60), 0.75f, 0.55f);
                    leafDark = hsb((int) (60 + rnd(s, 4) * 60), 0.80f, 0.35f);
                    leafLight = hsb((int) (60 + rnd(s, 4) * 60), 0.65f, 0.70f);
                }
            }

            int clusters = 14 + (int) (rnd(s, 5) * 6);
            double baseR = 0.4 + 0.2 * rnd(s, 3);
            for (int i = 0; i < clusters; i++) {
                double angle = rnd(s, 10 + i) * Math.PI * 2;
                double dist = rnd(s, 20 + i) * 0.8;
                double cx = Math.cos(angle) * dist + windSway * 0.5;
                double cy = trunkH * 0.8 + Math.sin(angle) * dist * 0.6;
                double cr = baseR * (0.5 + 0.5 * rnd(s, 30 + i));
                ColorRGBA cc = i % 3 == 0 ? leafDark : (i % 3 == 1 ? leaf : leafLight);
                b.ellipseGrad(cx, cy, cr, cr * 0.9, darker(cc), cc);   // kazda kepa miekko cieniowana
            }
            for (int i = 0; i < 4; i++) {                              // rozswietlenie od slonca (gora-lewo)
                double cx = -0.35 + rnd(s, 40 + i) * 0.45 + windSway * 0.5;
                double cy = trunkH * 0.8 + 0.30 + rnd(s, 50 + i) * 0.35;
                b.ellipse(cx, cy, baseR * 0.42, baseR * 0.36, leafLight);
            }
            if (season == 0) {                                         // wiosna: kwiecie
                for (int i = 0; i < 6; i++) {
                    double cx = (rnd(s, 60 + i) - 0.5) * 1.3 + windSway * 0.5;
                    double cy = trunkH * 0.8 + (rnd(s, 70 + i) - 0.3) * 0.9;
                    b.ellipse(cx, cy, 0.07, 0.07, new ColorRGBA(1f, 0.78f, 0.86f, 1f));
                }
            } else if (season == 1 && rnd(s, 80) < 0.5) {              // lato: owoce z blikiem
                for (int i = 0; i < 4; i++) {
                    double cx = (rnd(s, 81 + i) - 0.5) * 1.1 + windSway * 0.5;
                    double cy = trunkH * 0.8 + (rnd(s, 86 + i) - 0.4) * 0.8;
                    b.ellipse(cx, cy, 0.06, 0.06, new ColorRGBA(0.92f, 0.18f, 0.20f, 1f));
                    b.ellipse(cx - 0.02, cy + 0.02, 0.02, 0.02, new ColorRGBA(1f, 0.75f, 0.75f, 1f));
                }
            } else if (season == 3) {                                  // zima: czapy sniegu na koronie
                for (int i = 0; i < 5; i++) {
                    double cx = (rnd(s, 90 + i) - 0.5) * 1.2 + windSway * 0.5;
                    double cy = trunkH * 0.8 + 0.38 + rnd(s, 95 + i) * 0.4;
                    b.ellipse(cx, cy, baseR * 0.48, baseR * 0.26, snow);
                }
            }
        }
        return b.build();
    }

    private Shape buildFlora(Flora.Type type, long s) {
        B b = new B();
        double u = 0.45 + 0.25 * rnd(s, 1);
        switch (type) {
            case FLOWER -> {
                ColorRGBA stem = new ColorRGBA(0.20f, 0.58f, 0.20f, 1f);
                ColorRGBA stemLt = new ColorRGBA(0.36f, 0.74f, 0.30f, 1f);
                ColorRGBA[] pal = {
                    new ColorRGBA(1.0f, 0.3f, 0.4f, 1f), new ColorRGBA(1.0f, 0.9f, 0.2f, 1f),
                    new ColorRGBA(0.7f, 0.4f, 1.0f, 1f), new ColorRGBA(1.0f, 1.0f, 1.0f, 1f)
                };
                ColorRGBA petal = pal[(int) (rnd(s, 2) * pal.length)];
                ColorRGBA petalDk = darker(petal);
                ColorRGBA petalLt = lerp(petal, new ColorRGBA(1f, 1f, 1f, 1f), 0.45f);
                double bend = (rnd(s, 9) - 0.5) * 0.30 * u;      // kazdy kwiat wygiety inaczej
                double cy = u * 1.12;

                // LODYGA: lekko wygieta, z jasnym grzbietem i dwoma listkami
                b.line(0, 0, bend, cy, u * 0.085, stem);
                b.line(0, u * 0.15, bend * 0.9, cy, u * 0.035, stemLt);
                b.ellipseRot(-u * 0.22 + bend * 0.3, u * 0.48, u * 0.26, u * 0.09, 0.45, stem);
                b.ellipseRot(u * 0.20 + bend * 0.5, u * 0.72, u * 0.22, u * 0.08, -0.40, stemLt);
                b.ellipse(0, u * 0.03, u * 0.18, u * 0.05, new ColorRGBA(0f, 0f, 0f, 0.12f));   // cien u nasady

                // PLATKI: dwie warstwy obroconych elips - kwiatostan zamiast wienca kolek
                int n = 5 + (int) (rnd(s, 3) * 3);
                double pr = u * 0.46;
                for (int i = 0; i < n; i++) {                    // warstwa tylna (ciemniejsza)
                    double a = (i + 0.5) / n * Math.PI * 2;
                    b.ellipseRot(bend + Math.cos(a) * pr * 0.62, cy + Math.sin(a) * pr * 0.62,
                            pr * 0.62, pr * 0.30, a, petalDk);
                }
                for (int i = 0; i < n; i++) {                    // warstwa przednia z rozswietleniem
                    double a = i / (double) n * Math.PI * 2;
                    double px = bend + Math.cos(a) * pr * 0.60;
                    double py = cy + Math.sin(a) * pr * 0.60;
                    b.ellipseRot(px, py, pr * 0.60, pr * 0.28, a, petal);
                    b.ellipseRot(px + Math.cos(a) * pr * 0.12, py + Math.sin(a) * pr * 0.12,
                            pr * 0.26, pr * 0.11, a, petalLt);   // blask na koncu platka
                }
                // SRODEK: gradient + pylniki
                b.ellipseGrad(bend, cy, pr * 0.34, pr * 0.34,
                        new ColorRGBA(0.85f, 0.55f, 0.10f, 1f), new ColorRGBA(1.0f, 0.85f, 0.25f, 1f));
                for (int i = 0; i < 5; i++) {
                    double a = rnd(s, 30 + i) * Math.PI * 2, rr = pr * 0.20 * rnd(s, 40 + i);
                    b.ellipse(bend + Math.cos(a) * rr, cy + Math.sin(a) * rr, pr * 0.05, pr * 0.05,
                            new ColorRGBA(0.55f, 0.35f, 0.08f, 1f));
                }
            }
            case MUSHROOM -> {
                boolean red = rnd(s, 2) < 0.5;
                ColorRGBA cap = red ? new ColorRGBA(0.92f, 0.18f, 0.10f, 1f)
                        : new ColorRGBA(0.78f, 0.50f, 0.22f, 1f);
                ColorRGBA capLt = lerp(cap, new ColorRGBA(1f, 1f, 0.9f, 1f), 0.35f);
                ColorRGBA stalk = new ColorRGBA(0.94f, 0.92f, 0.86f, 1f);
                ColorRGBA stalkDk = new ColorRGBA(0.72f, 0.69f, 0.62f, 1f);
                ColorRGBA gills = new ColorRGBA(0.60f, 0.56f, 0.50f, 1f);
                ColorRGBA moss = new ColorRGBA(0.30f, 0.46f, 0.24f, 1f);

                b.ellipse(0, u * 0.04, u * 0.55, u * 0.09, new ColorRGBA(0f, 0f, 0f, 0.14f));   // cien
                b.ellipse(-u * 0.42, u * 0.05, u * 0.16, u * 0.05, moss);                        // sciolka
                b.ellipse(u * 0.40, u * 0.04, u * 0.13, u * 0.045, darker(moss));

                // MALY GRZYBEK OBOK: grzyby rosna kepami, nie pojedynczo
                double mx = (rnd(s, 5) < 0.5 ? -1 : 1) * u * 0.42;
                b.rectGrad(mx - u * 0.06, 0, u * 0.12, u * 0.30, stalkDk, stalk);
                b.arcGrad(mx, u * 0.30, u * 0.24, u * 0.20, 0, Math.PI, darker(cap), cap);
                b.ellipse(mx - u * 0.07, u * 0.38, u * 0.08, u * 0.05, capLt);

                // TRZON: zwezony ku gorze, zgrubialy u podstawy, z pierscieniem
                b.rectGrad(-u * 0.12, 0, u * 0.24, u * 0.66, stalkDk, stalk);
                b.ellipseGrad(0, u * 0.06, u * 0.19, u * 0.09, stalkDk, stalk);                  // bulwa
                b.ellipse(0, u * 0.46, u * 0.17, u * 0.045, stalkDk);                            // pierscien
                b.line(-u * 0.06, u * 0.10, -u * 0.06, u * 0.62, u * 0.03, stalk);              // jasny grzbiet

                // BLASZKI pod kapeluszem (spod grzyba - detal, ktory czyta sie od razu)
                b.arc(0, u * 0.70, u * 0.52, u * 0.16, Math.PI, Math.PI * 2, gills);
                for (int i = -2; i <= 2; i++) {
                    b.line(i * u * 0.16, u * 0.68, i * u * 0.19, u * 0.58, u * 0.018, darker(gills));
                }
                // KAPELUSZ: kopula z gradientem i rozswietleniem gora-lewo
                b.arcGrad(0, u * 0.70, u * 0.56, u * 0.46, 0, Math.PI, darker(cap), cap);
                b.ellipse(-u * 0.20, u * 0.90, u * 0.22, u * 0.11, capLt);
                b.arc(0, u * 0.70, u * 0.56, u * 0.46, Math.PI * 0.05, Math.PI * 0.25, darker(darker(cap)));  // cien z prawej

                int dots = 2 + (int) (rnd(s, 3) * 3);
                for (int i = 0; i < dots; i++) {                                                 // kropki muchomora
                    double dx = (rnd(s, 10 + i) - 0.5) * u * 0.72;
                    double dy = u * (0.76 + 0.14 * rnd(s, 20 + i));
                    double dr = u * (0.045 + 0.03 * rnd(s, 30 + i));
                    b.ellipse(dx, dy, dr, dr * 0.85, new ColorRGBA(1f, 1f, 0.97f, 1f));
                    b.ellipse(dx - dr * 0.25, dy + dr * 0.25, dr * 0.35, dr * 0.3,
                            new ColorRGBA(0.85f, 0.85f, 0.80f, 1f));                             // cieniowanie kropki
                }
            }
            case BERRY -> {
                ColorRGBA bush = new ColorRGBA(0.20f, 0.50f, 0.15f, 1f);
                ColorRGBA bushLt = lerp(bush, new ColorRGBA(1f, 1f, 1f, 1f), 0.25f);
                ColorRGBA berry = new ColorRGBA(0.9f, 0.1f, 0.2f, 1f);
                ColorRGBA berryDk = darker(berry);
                ColorRGBA stem = new ColorRGBA(0.16f, 0.34f, 0.12f, 1f);
                // krzak: 3 cieniowane kepy (ciemna podstawa, jasny wierzch) + rozswietlenie od slonca
                b.ellipseGrad(-u * 0.28, u * 0.40, u * 0.42, u * 0.34, darker(bush), bush);
                b.ellipseGrad(u * 0.28, u * 0.38, u * 0.40, u * 0.32, darker(bush), bush);
                b.ellipseGrad(0, u * 0.55, u * 0.44, u * 0.36, bush, bushLt);
                b.ellipse(-u * 0.15, u * 0.70, u * 0.22, u * 0.14, bushLt);   // swiatlo na czubku (gora-lewo)
                // listki wystajace z korony
                b.ellipse(-u * 0.42, u * 0.66, u * 0.10, u * 0.055, bushLt);
                b.ellipse(u * 0.40, u * 0.60, u * 0.10, u * 0.055, bush);
                b.ellipse(u * 0.08, u * 0.82, u * 0.09, u * 0.05, bushLt);
                // grona jagod: szypulka + owoc z ciemnym spodem i blikiem, rozne wielkosci
                double[][] fruit = {
                    {-0.26, 0.48, 0.16}, {-0.08, 0.36, 0.14}, {0.24, 0.44, 0.17},
                    {0.10, 0.58, 0.13}, {-0.34, 0.30, 0.12}, {0.36, 0.28, 0.11}
                };
                for (int i = 0; i < fruit.length; i++) {
                    double fx = u * fruit[i][0], fy = u * fruit[i][1], fr = u * fruit[i][2];
                    boolean ripe = rnd(s, 40 + i) < 0.8;               // co piata niedojrzala
                    ColorRGBA base = ripe ? berry : new ColorRGBA(0.85f, 0.45f, 0.25f, 1f);
                    b.line(fx, fy + fr * 0.8, fx + fr * 0.3, fy + fr * 1.6, u * 0.025, stem);   // szypulka
                    b.ellipseGrad(fx, fy, fr, fr, ripe ? berryDk : darker(base), base);         // owoc
                    b.ellipse(fx - fr * 0.30, fy + fr * 0.30, fr * 0.30, fr * 0.30,
                            new ColorRGBA(1.0f, 0.62f, 0.62f, 1f));                             // blik
                    b.ellipse(fx - fr * 0.18, fy + fr * 0.42, fr * 0.12, fr * 0.12,
                            new ColorRGBA(1.0f, 0.92f, 0.92f, 1f));                             // iskra blasku
                }
            }
            case HERB -> {
                ColorRGBA stem = new ColorRGBA(0.28f, 0.52f, 0.24f, 1f);
                ColorRGBA leaf = new ColorRGBA(0.36f, 0.66f, 0.30f, 1f);
                ColorRGBA leafLt = new ColorRGBA(0.55f, 0.82f, 0.42f, 1f);
                ColorRGBA bud = new ColorRGBA(0.72f, 0.78f, 0.92f, 1f);   // drobne, blade kwiatostany
                b.ellipse(0, u * 0.03, u * 0.30, u * 0.07, new ColorRGBA(0f, 0f, 0f, 0.12f));
                // KEPA lodyg rozchodzacych sie z jednego korzenia - tak rosna ziola
                int stems = 3 + (int) (rnd(s, 2) * 3);
                for (int i = 0; i < stems; i++) {
                    double lean = (i - (stems - 1) / 2.0) * 0.16 + (rnd(s, 10 + i) - 0.5) * 0.10;
                    double h = u * (0.62 + 0.34 * rnd(s, 20 + i));
                    double tipX = Math.sin(lean) * h, tipY = Math.cos(lean) * h;
                    b.line(0, u * 0.05, tipX, tipY, u * 0.05, stem);
                    // listki parzyste wzdluz lodygi - charakterystyczny znak ziela
                    for (int k = 1; k <= 2; k++) {
                        double lt = k / 3.0;
                        double lx = tipX * lt, ly = tipY * lt + u * 0.05;
                        b.ellipseRot(lx - u * 0.13, ly, u * 0.15, u * 0.05, lean + 0.9,
                                k == 1 ? leaf : leafLt);
                        b.ellipseRot(lx + u * 0.13, ly, u * 0.15, u * 0.05, lean - 0.9,
                                k == 1 ? leafLt : leaf);
                    }
                    if (rnd(s, 30 + i) < 0.55) {   // baldach na czubku niektorych lodyg
                        b.ellipse(tipX, tipY + u * 0.05, u * 0.07, u * 0.05, bud);
                        b.ellipse(tipX - u * 0.05, tipY + u * 0.02, u * 0.045, u * 0.035, bud);
                        b.ellipse(tipX + u * 0.05, tipY + u * 0.02, u * 0.045, u * 0.035, bud);
                    }
                }
            }
        }
        return b.build();
    }

    private Shape buildRaindrop() {
        B b = new B();
        ColorRGBA core = new ColorRGBA(0.72f, 0.82f, 0.98f, 0.85f);
        ColorRGBA tail = new ColorRGBA(0.55f, 0.66f, 0.90f, 0.30f);
        ColorRGBA glint = new ColorRGBA(0.95f, 0.98f, 1.0f, 0.9f);
        // smuga: gasnie ku gorze (kropla "ciagnie" za soba slad w ruchu)
        b.line(0.14, -0.55, -0.06, 0.20, 0.05, core);
        b.line(-0.06, 0.20, -0.14, 0.55, 0.032, tail);
        // pekata glowka kropli u dolu + blik
        b.ellipseGrad(0.15, -0.56, 0.075, 0.10, new ColorRGBA(0.45f, 0.58f, 0.85f, 0.9f), core);
        b.ellipse(0.12, -0.53, 0.028, 0.035, glint);
        return b.build();
    }

    private Shape buildSmoke(int f) {
        B b = new B();
        float g = 0.30f + f * 0.06f;                        // wyzsze klaby jasniejsze i rzadsze
        float a = 0.52f - f * 0.10f;
        ColorRGBA core = new ColorRGBA(g * 0.72f, g * 0.72f, g * 0.78f, a);          // ciemny spod
        ColorRGBA lit = new ColorRGBA(g * 1.35f, g * 1.33f, g * 1.30f, a * 0.85f);   // swiatlo gora-lewo
        ColorRGBA edge = new ColorRGBA(g, g, g * 1.05f, a * 0.45f);                   // rzadki obrys
        long s = 4242L + f;
        double grow = 1.0 + f * 0.22;                        // klab pecznieje wznoszac sie

        // 7 kul roznej wielkosci = klebiasty obrys zamiast trzech plackow
        double[][] puff = {{-0.16, 0.02, 0.30}, {0.14, 0.08, 0.26}, {-0.02, 0.20, 0.24},
        {0.22, 0.24, 0.18}, {-0.24, 0.16, 0.17}, {0.04, 0.34, 0.15},
        {-0.12, 0.32, 0.13}};
        for (int i = 0; i < puff.length; i++) {
            double px = puff[i][0] * grow + (rnd(s, 10 + i) - 0.5) * 0.05;
            double py = puff[i][1] * grow;
            double pr = puff[i][2] * grow * (0.85 + 0.3 * rnd(s, 20 + i));
            b.ellipseGrad(px, py, pr, pr * 0.88, edge, core);                 // miekka kula
            b.ellipse(px - pr * 0.28, py + pr * 0.30, pr * 0.42, pr * 0.32, lit);   // rozswietlenie
        }
        return b.build();
    }

    private Shape buildAsh() {
        B b = new B();
        b.ellipse(0, 0, 0.13, 0.11, new ColorRGBA(1.0f, 0.45f, 0.12f, 0.22f));   // poswiata zaru
        // nieregularny wegielek: ciemny placek z rozzarzonymi pekniesciami
        b.ellipseRot(0, 0, 0.075, 0.05, 0.4, new ColorRGBA(0.22f, 0.16f, 0.14f, 1f));
        b.ellipseRot(0.02, 0.015, 0.045, 0.03, -0.3, new ColorRGBA(0.35f, 0.25f, 0.20f, 1f));
        b.line(-0.045, -0.01, 0.035, 0.02, 0.018, new ColorRGBA(1.0f, 0.55f, 0.15f, 1f));   // zar w szczelinie
        b.ellipse(0.03, 0.025, 0.022, 0.018, new ColorRGBA(1.0f, 0.85f, 0.45f, 1f));        // najgoretszy punkt
        return b.build();
    }

    private Shape buildLeaf(int v) {
        B b = new B();
        ColorRGBA c = switch (v) {
            case 0 ->
                new ColorRGBA(0.85f, 0.30f, 0.15f, 1f);   // czerwien
            case 1 ->
                new ColorRGBA(0.90f, 0.65f, 0.20f, 1f);   // zloto
            default ->
                new ColorRGBA(0.65f, 0.40f, 0.18f, 1f);  // braz
        };
        ColorRGBA lt = lerp(c, new ColorRGBA(1f, 1f, 0.85f, 1f), 0.35f);
        double tilt = 0.35 + v * 0.25;                            // kazdy wariant lezy inaczej
        // blaszka: dwie polowy pod katem = lisc widziany z boku w locie
        b.ellipseRot(0, 0, 0.17, 0.085, tilt, c);
        b.ellipseRot(0.02, 0.02, 0.13, 0.055, tilt + 0.25, lt);   // rozswietlona polowa
        // nerw glowny + boczne
        double ex = Math.cos(tilt) * 0.16, ey = Math.sin(tilt) * 0.16;
        b.line(-ex, -ey, ex, ey, 0.016, darker(c));
        b.line(0, 0, -ey * 0.35, ex * 0.35, 0.010, darker(c));
        b.line(ex * 0.45, ey * 0.45, ex * 0.45 - ey * 0.30, ey * 0.45 + ex * 0.30, 0.010, darker(c));
        b.line(-ex * 0.45, -ey * 0.45, -ex * 0.45 + ey * 0.30, -ey * 0.45 - ex * 0.30, 0.010, darker(c));
        b.line(-ex, -ey, -ex * 1.55, -ey * 1.55, 0.022, darker(darker(c)));   // ogonek
        return b.build();
    }

    private Shape buildSnowflake() {
        B b = new B();
        ColorRGBA w = new ColorRGBA(0.97f, 0.98f, 1.0f, 1f);
        ColorRGBA halo = new ColorRGBA(0.85f, 0.92f, 1.0f, 0.25f);
        b.ellipse(0, 0, 0.21, 0.21, halo);                       // miekka poswiata
        // szesc ramion z odnogami - kryształ, nie krzyzyk
        for (int i = 0; i < 3; i++) {
            double a = i * Math.PI / 3;
            double dx = Math.cos(a) * 0.17, dy = Math.sin(a) * 0.17;
            b.line(-dx, -dy, dx, dy, 0.032, w);
            // odnogi na koncach ramion (charakterystyczne rozgalezienia platka)
            double px = Math.cos(a + 0.6) * 0.055, py = Math.sin(a + 0.6) * 0.055;
            b.line(dx * 0.62, dy * 0.62, dx * 0.62 + px, dy * 0.62 + py, 0.022, w);
            b.line(dx * 0.62, dy * 0.62, dx * 0.62 - py, dy * 0.62 + px, 0.022, w);
            b.line(-dx * 0.62, -dy * 0.62, -dx * 0.62 + px, -dy * 0.62 - py, 0.022, w);
            b.line(-dx * 0.62, -dy * 0.62, -dx * 0.62 - py, -dy * 0.62 + px, 0.022, w);
        }
        b.ellipse(0, 0, 0.055, 0.055, new ColorRGBA(1f, 1f, 1f, 1f));   // jasny rdzen
        return b.build();
    }

    private Shape buildCaravan(int frame) {
        B b = new B();
        double u = 1.0;
        double step = frame == 1 ? 0.05 : (frame == 2 ? -0.05 : 0);
        ColorRGBA mule = new ColorRGBA(0.55f, 0.42f, 0.30f, 1f);
        ColorRGBA muleLt = lerp(mule, new ColorRGBA(1f, 1f, 1f, 1f), 0.28f);
        ColorRGBA pack = new ColorRGBA(0.70f, 0.55f, 0.25f, 1f);
        ColorRGBA pack2 = new ColorRGBA(0.55f, 0.30f, 0.30f, 1f);      // drugi tobol - bordowy
        ColorRGBA robe = new ColorRGBA(0.35f, 0.45f, 0.40f, 1f);
        ColorRGBA skin = new ColorRGBA(0.85f, 0.68f, 0.52f, 1f);
        ColorRGBA rope = new ColorRGBA(0.80f, 0.72f, 0.50f, 1f);
        ColorRGBA dark = new ColorRGBA(0.10f, 0.10f, 0.12f, 1f);

        // ----- MUL (4 nogi z krokiem, cieniowany tulow, ogon, uprzaz) -----
        b.rect(0.00 * u, (0.10 + step) * u, 0.09 * u, 0.36 * u, darker(mule));   // tylna para
        b.rect(0.34 * u, (0.10 - step) * u, 0.09 * u, 0.36 * u, darker(mule));
        b.rect(0.10 * u, (0.10 - step) * u, 0.09 * u, 0.36 * u, mule);           // przednia para (jasniejsza = blizsza)
        b.rect(0.44 * u, (0.10 + step) * u, 0.09 * u, 0.36 * u, mule);
        b.ellipse(0.04 * u, (0.10 + step) * u, 0.06 * u, 0.03 * u, dark);        // kopyta
        b.ellipse(0.48 * u, (0.10 + step) * u, 0.06 * u, 0.03 * u, dark);
        b.line(-0.30 * u, 0.60 * u, -0.48 * u, 0.34 * u, 0.045 * u, darker(mule));   // ogon
        b.ellipse(-0.48 * u, 0.32 * u, 0.055 * u, 0.075 * u, dark);              // kita
        b.ellipseGrad(0.10 * u, 0.55 * u, 0.42 * u, 0.26 * u, darker(mule), mule);   // tulow
        b.ellipse(0.14 * u, 0.42 * u, 0.26 * u, 0.10 * u, muleLt);               // jasny brzuch
        // leb z pyskiem, uchem, okiem i grzywa
        b.ellipseGrad(0.55 * u, 0.75 * u, 0.16 * u, 0.16 * u, darker(mule), mule);
        b.ellipse(0.68 * u, 0.70 * u, 0.10 * u, 0.07 * u, muleLt);               // jasny pysk
        b.ellipse(0.74 * u, 0.71 * u, 0.025 * u, 0.02 * u, dark);                // nozdrze
        b.ellipse(0.50 * u, 0.92 * u, 0.045 * u, 0.11 * u, mule);                // dlugie ucho (mul!)
        b.ellipse(0.58 * u, 0.92 * u, 0.045 * u, 0.11 * u, darker(mule));
        b.ellipse(0.57 * u, 0.79 * u, 0.045 * u, 0.045 * u, new ColorRGBA(0.95f, 0.95f, 0.98f, 1f));   // oko
        b.ellipse(0.575 * u, 0.785 * u, 0.025 * u, 0.025 * u, dark);
        b.line(0.42 * u, 0.86 * u, 0.34 * u, 0.72 * u, 0.05 * u, darker(mule));  // grzywa
        // uprzaz: pasek przez pysk + wodze do dloni poganiacza + dzwoneczek
        b.line(0.62 * u, 0.80 * u, 0.62 * u, 0.68 * u, 0.02 * u, pack2);
        b.line(0.55 * u, 0.68 * u, -0.18 * u, 0.78 * u, 0.015 * u, rope);        // wodze
        b.ellipse(0.55 * u, 0.62 * u, 0.03 * u, 0.035 * u, new ColorRGBA(0.95f, 0.82f, 0.30f, 1f));   // dzwoneczek

        // ----- TOBOLY (dwa kolory, przewiazane lina, zwiniety dywan) -----
        b.ellipseGrad(-0.06 * u, 0.82 * u, 0.20 * u, 0.17 * u, darker(pack2), pack2);   // bordowy z tylu
        b.ellipseGrad(0.16 * u, 0.84 * u, 0.22 * u, 0.18 * u, darker(pack), pack);      // zloty z przodu
        b.line(-0.20 * u, 0.74 * u, 0.32 * u, 0.76 * u, 0.02 * u, rope);          // lina wiazaca
        b.line(0.05 * u, 0.98 * u, 0.05 * u, 0.66 * u, 0.02 * u, rope);
        b.rect(-0.02 * u, 0.96 * u, 0.26 * u, 0.07 * u, new ColorRGBA(0.45f, 0.55f, 0.75f, 1f));   // zwiniety dywan
        b.ellipse(-0.02 * u, 0.995 * u, 0.035 * u, 0.035 * u, new ColorRGBA(0.30f, 0.38f, 0.55f, 1f)); // zawiniecie

        // ----- POGANIACZ (nogi w kroku, szata z pasem, wor, glowa w chuscie, reka z wodzami) -----
        b.rect(-0.42 * u, (0.02 + step) * u, 0.09 * u, 0.30 * u, darker(robe));   // nogi
        b.rect(-0.30 * u, (0.02 - step) * u, 0.09 * u, 0.30 * u, darker(robe));
        b.ellipse(-0.38 * u + step * u, 0.04 * u, 0.07 * u, 0.035 * u, dark);     // buty
        b.ellipse(-0.26 * u - step * u, 0.04 * u, 0.07 * u, 0.035 * u, dark);
        b.rectGrad(-0.45 * u, 0.30 * u, 0.26 * u, 0.60 * u, darker(robe), robe);  // szata
        b.rect(-0.45 * u, 0.52 * u, 0.26 * u, 0.06 * u, pack2);                   // pas
        b.ellipse(-0.50 * u, 0.72 * u, 0.13 * u, 0.16 * u, darker(pack));         // wor na plecach
        b.line(-0.24 * u, 0.82 * u, -0.16 * u, 0.77 * u, 0.05 * u, robe);         // ramie do wodzy
        b.ellipse(-0.15 * u, 0.77 * u, 0.045 * u, 0.045 * u, skin);               // dlon
        b.ellipseGrad(-0.32 * u, 1.02 * u, 0.15 * u, 0.16 * u, darker(skin), skin);   // glowa
        b.arc(-0.32 * u, 1.06 * u, 0.16 * u, 0.14 * u, 0, Math.PI, pack);         // chusta
        b.rect(-0.47 * u, 0.98 * u, 0.06 * u, 0.10 * u, pack);                    // koniec chusty
        b.ellipse(-0.27 * u, 1.02 * u, 0.025 * u, 0.025 * u, dark);               // oko
        // kostur wedrowny w drugiej rece
        b.line(-0.52 * u, 0.10 * u, -0.56 * u, 1.10 * u, 0.035 * u, new ColorRGBA(0.45f, 0.32f, 0.18f, 1f));
        return b.build();
    }

    private Shape buildBandit(int frame) {
        B b = new B();
        double u = 1.0;
        double stride = frame == 1 ? 0.10 : (frame == 2 ? -0.10 : 0);   // wykrok nog (poziomy!)
        double swing = frame == 1 ? 0.10 : (frame == 2 ? -0.10 : 0);    // zamach toporem
        double flap = frame == 1 ? 0.06 : (frame == 2 ? -0.04 : 0);     // powiew plaszcza
        ColorRGBA cloak = new ColorRGBA(0.28f, 0.14f, 0.16f, 1f);
        ColorRGBA cloakLt = lerp(cloak, new ColorRGBA(1f, 1f, 1f, 1f), 0.22f);
        ColorRGBA leather = new ColorRGBA(0.40f, 0.28f, 0.18f, 1f);
        ColorRGBA hood = new ColorRGBA(0.16f, 0.13f, 0.15f, 1f);
        ColorRGBA skin = new ColorRGBA(0.80f, 0.62f, 0.48f, 1f);
        ColorRGBA mask = new ColorRGBA(0.10f, 0.10f, 0.12f, 1f);
        ColorRGBA haft = new ColorRGBA(0.45f, 0.30f, 0.16f, 1f);
        ColorRGBA blade = new ColorRGBA(0.78f, 0.80f, 0.85f, 1f);
        ColorRGBA steel = new ColorRGBA(0.55f, 0.57f, 0.62f, 1f);
        ColorRGBA stud = new ColorRGBA(0.62f, 0.60f, 0.55f, 1f);
        ColorRGBA dark = new ColorRGBA(0.06f, 0.06f, 0.08f, 1f);

        // ----- PLASZCZ Z TYLU (pod sylwetka), powiewa -----
        b.tri(-0.14 * u, 1.15 * u, (-0.44 - flap * 2) * u, (0.18 + flap) * u, -0.02 * u, 0.30 * u, darker(cloak));
        b.tri(-0.14 * u, 1.15 * u, (-0.30 - flap * 3) * u, (0.10 + flap) * u, (-0.44 - flap * 2) * u, (0.18 + flap) * u, cloak);

        // ----- NOGI: linie z WYKROKIEM (marsz widoczny jak u NPC) + buty na koncach -----
        b.line(-0.08 * u, 0.46 * u, (-0.08 - stride) * u, 0.05 * u, 0.13 * u, darker(leather));
        b.line(0.10 * u, 0.46 * u, (0.10 + stride) * u, 0.05 * u, 0.13 * u, leather);
        b.ellipse((-0.10 - stride) * u, 0.04 * u, 0.10 * u, 0.045 * u, dark);   // buty
        b.ellipse((0.12 + stride) * u, 0.04 * u, 0.10 * u, 0.045 * u, dark);
        b.line((-0.08 - stride * 0.6) * u, 0.22 * u, (-0.02 - stride * 0.6) * u, 0.19 * u, 0.025 * u, hood);   // owijki
        b.line((0.10 + stride * 0.6) * u, 0.22 * u, (0.16 + stride * 0.6) * u, 0.19 * u, 0.025 * u, hood);

        // ----- TULOW: cwiekowany kaftan, pas z klamra i nozem, plaszcz na ramieniu -----
        b.rectGrad(-0.20 * u, 0.38 * u, 0.40 * u, 0.72 * u, darker(leather), leather);
        b.line(-0.20 * u, 0.86 * u, 0.20 * u, 0.86 * u, 0.02 * u, darker(leather));
        b.line(0.0 * u, 0.44 * u, 0.0 * u, 1.06 * u, 0.018 * u, darker(leather));
        b.ellipse(-0.13 * u, 0.98 * u, 0.02 * u, 0.02 * u, stud);
        b.ellipse(0.13 * u, 0.98 * u, 0.02 * u, 0.02 * u, stud);
        b.ellipse(-0.13 * u, 0.70 * u, 0.02 * u, 0.02 * u, stud);
        b.ellipse(0.13 * u, 0.70 * u, 0.02 * u, 0.02 * u, stud);
        b.rect(-0.20 * u, 0.52 * u, 0.40 * u, 0.08 * u, hood);
        b.rect(-0.035 * u, 0.525 * u, 0.07 * u, 0.07 * u, stud);
        b.line(-0.15 * u, 0.52 * u, -0.11 * u, 0.36 * u, 0.035 * u, steel);
        b.rect(-0.165 * u, 0.51 * u, 0.05 * u, 0.05 * u, haft);
        b.rect(-0.26 * u, 0.60 * u, 0.16 * u, 0.55 * u, cloak);
        b.rect(-0.26 * u, 0.60 * u, 0.04 * u, 0.55 * u, cloakLt);
        b.ellipse(-0.16 * u, 1.12 * u, 0.05 * u, 0.05 * u, stud);

        // ----- WOLNE RAMIE: wymach w przeciwfazie do nog -----
        b.line(-0.16 * u, 1.05 * u, (-0.26 + stride) * u, 0.66 * u, 0.08 * u, cloak);
        b.ellipse((-0.27 + stride) * u, 0.62 * u, 0.05 * u, 0.05 * u, skin);   // piesc

        // ----- RAMIE Z TOPOREM -----
        double ax = 0.34 + swing;
        b.line(0.16 * u, 1.05 * u, 0.30 * u, (0.72 + swing * 0.5) * u, 0.09 * u, leather);
        b.line(0.30 * u, (0.72 + swing * 0.5) * u, (ax + 0.035) * u, (0.55 + swing) * u, 0.08 * u, darker(leather));
        b.ellipse((ax + 0.035) * u, (0.55 + swing) * u, 0.055 * u, 0.055 * u, skin);

        // ----- TOPOR -----
        b.rectGrad(ax * u, 0.30 * u, 0.07 * u, 1.15 * u, darker(haft), haft);
        b.line((ax - 0.01) * u, 0.62 * u, (ax + 0.08) * u, 0.74 * u, 0.025 * u, hood);
        b.line((ax - 0.01) * u, 0.70 * u, (ax + 0.08) * u, 0.82 * u, 0.025 * u, hood);
        b.tri((ax + 0.06) * u, 1.42 * u, (ax + 0.30) * u, 1.36 * u, (ax + 0.06) * u, 1.18 * u, steel);
        b.tri((ax + 0.30) * u, 1.36 * u, (ax + 0.26) * u, 1.16 * u, (ax + 0.06) * u, 1.18 * u, blade);
        b.line((ax + 0.30) * u, 1.36 * u, (ax + 0.26) * u, 1.16 * u, 0.02 * u, new ColorRGBA(0.95f, 0.96f, 1.0f, 1f));
        b.rect((ax - 0.07) * u, 1.26 * u, 0.07 * u, 0.10 * u, steel);
        b.ellipse((ax + 0.035) * u, 1.44 * u, 0.045 * u, 0.03 * u, darker(haft));

        // ----- GLOWA: kaptur POD twarza, potem twarz i detale NA WIERZCHU -----
        b.ellipse(0, 1.34 * u, 0.25 * u, 0.26 * u, hood);                       // czasza kaptura (tlo)
        b.tri(-0.10 * u, 1.54 * u, 0.10 * u, 1.54 * u, (0.06 + flap) * u, 1.74 * u, hood);   // szpic
        b.arc(0, 1.34 * u, 0.25 * u, 0.26 * u, Math.PI * 0.25, Math.PI * 0.75,
                lerp(hood, new ColorRGBA(1f, 1f, 1f, 1f), 0.12f));              // rozjasniony czubek (nad glowa, nie na twarzy)
        b.ellipseGrad(0, 1.30 * u, 0.17 * u, 0.18 * u, darker(skin), skin);     // twarz w otworze kaptura
        b.ellipse(0, 1.20 * u, 0.12 * u, 0.08 * u, darker(darker(skin)));       // zarost
        b.rect(-0.17 * u, 1.29 * u, 0.34 * u, 0.11 * u, mask);                  // maska na oczy
        b.ellipse(-0.075 * u, 1.345 * u, 0.05 * u, 0.028 * u, new ColorRGBA(0.95f, 0.93f, 0.85f, 1f));   // oczy - jasne szpary
        b.ellipse(0.075 * u, 1.345 * u, 0.05 * u, 0.028 * u, new ColorRGBA(0.95f, 0.93f, 0.85f, 1f));
        b.ellipse(-0.068 * u, 1.345 * u, 0.02 * u, 0.02 * u, dark);             // zrenice zwezone
        b.ellipse(0.082 * u, 1.345 * u, 0.02 * u, 0.02 * u, dark);
        b.line(-0.05 * u, 1.395 * u, -0.105 * u, 1.375 * u, 0.018 * u, dark);   // zmarszczone brwi
        b.line(0.05 * u, 1.395 * u, 0.105 * u, 1.375 * u, 0.018 * u, dark);
        b.line(-0.055 * u, 1.205 * u, 0.045 * u, 1.19 * u, 0.02 * u,
                new ColorRGBA(0.45f, 0.22f, 0.20f, 1f));                        // usta - krzywy grymas
        b.line(0.10 * u, 1.26 * u, 0.14 * u, 1.16 * u, 0.015 * u, new ColorRGBA(0.60f, 0.38f, 0.32f, 1f));   // blizna
        return b.build();
    }

    private Shape buildSage(int frame) {
        B b = new B();
        double u = 1.0;
        double step = frame == 1 ? 0.06 : (frame == 2 ? -0.06 : 0);
        ColorRGBA robe = new ColorRGBA(0.25f, 0.35f, 0.60f, 1f);
        ColorRGBA robeLt = lerp(robe, new ColorRGBA(1f, 1f, 1f, 1f), 0.25f);
        ColorRGBA skin = new ColorRGBA(0.85f, 0.68f, 0.52f, 1f);
        ColorRGBA book = new ColorRGBA(0.70f, 0.20f, 0.20f, 1f);
        ColorRGBA beard = new ColorRGBA(0.85f, 0.85f, 0.88f, 1f);
        ColorRGBA gold = new ColorRGBA(0.90f, 0.78f, 0.32f, 1f);
        ColorRGBA dark = new ColorRGBA(0.10f, 0.10f, 0.12f, 1f);

        // nogi w kroku + buty
        b.rect(-0.15 * u, (0.0 + step) * u, 0.12 * u, 0.34 * u, darker(robe));
        b.rect(0.05 * u, (0.0 - step) * u, 0.12 * u, 0.34 * u, darker(robe));
        b.ellipse(-0.09 * u + step * u, 0.02 * u, 0.08 * u, 0.04 * u, dark);
        b.ellipse(0.11 * u - step * u, 0.02 * u, 0.08 * u, 0.04 * u, dark);

        // szata: gradient, jasna lamowka, pasek, gwiazdki uczonego
        b.rectGrad(-0.18 * u, 0.30 * u, 0.36 * u, 0.85 * u, darker(robe), robe);
        b.rect(-0.18 * u, 0.30 * u, 0.05 * u, 0.85 * u, robeLt);              // lamowka z przodu
        b.rect(-0.18 * u, 0.68 * u, 0.36 * u, 0.05 * u, gold);                // ozdobny pas
        b.ellipse(0.06 * u, 0.95 * u, 0.025 * u, 0.025 * u, gold);            // gwiazdki na szacie
        b.ellipse(-0.05 * u, 0.50 * u, 0.02 * u, 0.02 * u, gold);
        b.ellipse(0.10 * u, 0.42 * u, 0.02 * u, 0.02 * u, gold);

        // dluga laska z jarzacym krysztalem (znak medrca widoczny z daleka)
        double glow = frame == 1 ? 1.2 : (frame == 2 ? 0.85 : 1.0);
        b.line(-0.50 * u, 0.05 * u, -0.55 * u, 1.55 * u, 0.05 * u, new ColorRGBA(0.40f, 0.28f, 0.16f, 1f));
        b.ellipse(-0.56 * u, 1.62 * u, 0.10 * u * glow, 0.10 * u * glow, new ColorRGBA(0.55f, 0.85f, 1.0f, 0.5f));   // halo
        b.ellipseGrad(-0.56 * u, 1.62 * u, 0.055 * u, 0.07 * u, new ColorRGBA(0.25f, 0.55f, 0.95f, 1f), new ColorRGBA(0.8f, 0.95f, 1.0f, 1f));   // krysztal
        b.line(-0.50 * u, 1.50 * u, -0.62 * u, 1.50 * u, 0.02 * u, gold);     // okucie

        // ramie podtrzymujace ksiege + ksiega ze zlotym okuciem i kartkami
        b.line(0.10 * u, 0.95 * u, 0.28 * u, 0.72 * u, 0.07 * u, robe);
        b.rectGrad(0.20 * u, 0.55 * u, 0.26 * u, 0.32 * u, darker(book), book);
        b.rect(0.22 * u, 0.58 * u, 0.22 * u, 0.04 * u, new ColorRGBA(0.95f, 0.92f, 0.82f, 1f));   // kartki
        b.rect(0.20 * u, 0.68 * u, 0.26 * u, 0.03 * u, gold);                 // okucie
        b.ellipse(0.33 * u, 0.78 * u, 0.025 * u, 0.025 * u, gold);            // klamra
        b.ellipse(0.31 * u, 0.545 * u, 0.05 * u, 0.03 * u, skin);             // dlon pod ksiega

        // glowa: lysina z wiankiem siwych wlosow, broda, brwi, okulary, oczy, nos
        b.ellipseGrad(0, 1.45 * u, 0.20 * u, 0.22 * u, darker(skin), skin);
        b.arc(0, 1.42 * u, 0.21 * u, 0.20 * u, Math.PI * 1.1, Math.PI * 1.9, beard);   // wianek wlosow z tylu
        b.ellipse(0, 1.20 * u, 0.16 * u, 0.16 * u, beard);                    // broda
        b.ellipse(0, 1.14 * u, 0.10 * u, 0.12 * u, new ColorRGBA(0.92f, 0.92f, 0.95f, 1f));   // jasny srodek brody
        b.line(-0.10 * u, 1.55 * u, -0.03 * u, 1.56 * u, 0.025 * u, beard);   // krzaczaste brwi
        b.line(0.03 * u, 1.56 * u, 0.10 * u, 1.55 * u, 0.025 * u, beard);
        b.ellipse(-0.065 * u, 1.49 * u, 0.045 * u, 0.045 * u, new ColorRGBA(0.95f, 0.95f, 0.98f, 1f));   // oczy
        b.ellipse(0.065 * u, 1.49 * u, 0.045 * u, 0.045 * u, new ColorRGBA(0.95f, 0.95f, 0.98f, 1f));
        b.ellipse(-0.06 * u, 1.485 * u, 0.022 * u, 0.022 * u, dark);
        b.ellipse(0.06 * u, 1.485 * u, 0.022 * u, 0.022 * u, dark);
        b.arc(-0.065 * u, 1.49 * u, 0.055 * u, 0.055 * u, 0, Math.PI * 2, gold);   // okulary-druciaki
        b.arc(0.065 * u, 1.49 * u, 0.055 * u, 0.055 * u, 0, Math.PI * 2, gold);
        b.line(-0.012 * u, 1.49 * u, 0.012 * u, 1.49 * u, 0.012 * u, gold);   // mostek
        b.ellipse(0, 1.42 * u, 0.03 * u, 0.04 * u, darker(skin));             // nos
        return b.build();
    }

    private Shape buildTrader(int frame) {
        B b = new B();
        double u = 1.0;
        double step = frame == 1 ? 0.06 : (frame == 2 ? -0.06 : 0);
        ColorRGBA robe = new ColorRGBA(0.45f, 0.30f, 0.55f, 1f);
        ColorRGBA robeLt = lerp(robe, new ColorRGBA(1f, 1f, 1f, 1f), 0.25f);
        ColorRGBA skin = new ColorRGBA(0.85f, 0.68f, 0.52f, 1f);
        ColorRGBA sack = new ColorRGBA(0.60f, 0.45f, 0.25f, 1f);
        ColorRGBA rope = new ColorRGBA(0.80f, 0.72f, 0.50f, 1f);
        ColorRGBA gold = new ColorRGBA(0.95f, 0.82f, 0.30f, 1f);
        ColorRGBA dark = new ColorRGBA(0.10f, 0.10f, 0.12f, 1f);

        // nogi w kroku + buty
        b.rect(-0.15 * u, (0.0 + step) * u, 0.12 * u, 0.34 * u, darker(robe));
        b.rect(0.05 * u, (0.0 - step) * u, 0.12 * u, 0.34 * u, darker(robe));
        b.ellipse(-0.09 * u + step * u, 0.02 * u, 0.08 * u, 0.04 * u, dark);
        b.ellipse(0.11 * u - step * u, 0.02 * u, 0.08 * u, 0.04 * u, dark);

        // WOR NA PLECACH: cieniowany, przewiazany, z lata i wystajacymi towarami
        b.ellipseGrad(0.30 * u, 0.95 * u, 0.34 * u, 0.30 * u, darker(sack), sack);
        b.line(0.10 * u, 1.05 * u, 0.52 * u, 0.88 * u, 0.025 * u, rope);      // sznur wiazacy
        b.ellipse(0.40 * u, 0.86 * u, 0.08 * u, 0.06 * u, darker(darker(sack)));   // lata
        b.rect(0.20 * u, 1.16 * u, 0.07 * u, 0.14 * u, new ColorRGBA(0.35f, 0.55f, 0.35f, 1f));   // butelka
        b.ellipse(0.34 * u, 1.20 * u, 0.05 * u, 0.05 * u, new ColorRGBA(0.85f, 0.30f, 0.25f, 1f));  // owoc/towar
        // pasek wora przez piers
        b.line(0.12 * u, 1.10 * u, -0.10 * u, 0.55 * u, 0.045 * u, darker(sack));

        // szata: gradient, lamowka, pas z sakiewka (kupca poznasz po miesku)
        b.rectGrad(-0.18 * u, 0.30 * u, 0.36 * u, 0.85 * u, darker(robe), robe);
        b.rect(0.13 * u, 0.30 * u, 0.05 * u, 0.85 * u, robeLt);               // lamowka
        b.rect(-0.18 * u, 0.62 * u, 0.36 * u, 0.06 * u, new ColorRGBA(0.35f, 0.22f, 0.12f, 1f));   // pas
        b.ellipseGrad(-0.14 * u, 0.53 * u, 0.07 * u, 0.09 * u, darker(sack), sack);   // sakiewka
        b.line(-0.14 * u, 0.62 * u, -0.14 * u, 0.58 * u, 0.02 * u, rope);
        b.ellipse(-0.14 * u, 0.53 * u, 0.02 * u, 0.02 * u, gold);             // blysk monety

        // kostur z zawiniatkiem (wedrowny tobolek na koncu kija)
        b.line(-0.50 * u, 0.05 * u, -0.58 * u, 1.45 * u, 0.05 * u, darker(sack));
        b.ellipseGrad(-0.64 * u, 1.50 * u, 0.11 * u, 0.09 * u, darker(sack), new ColorRGBA(0.75f, 0.60f, 0.35f, 1f));   // tobolek
        b.line(-0.58 * u, 1.44 * u, -0.64 * u, 1.42 * u, 0.02 * u, rope);
        // ramie trzymajace kostur
        b.line(-0.10 * u, 0.95 * u, -0.30 * u, 0.80 * u, 0.07 * u, robe);
        b.ellipse(-0.33 * u, 0.78 * u, 0.045 * u, 0.045 * u, skin);           // dlon

        // glowa: czapka z piorkiem, oczy, nos, usmiech (kupiec zachwala towar)
        b.ellipseGrad(0, 1.45 * u, 0.20 * u, 0.22 * u, darker(skin), skin);
        b.arc(0, 1.52 * u, 0.21 * u, 0.16 * u, 0, Math.PI, darker(robe));     // czapka
        b.rect(-0.21 * u, 1.50 * u, 0.42 * u, 0.04 * u, robeLt);              // otok
        b.line(0.14 * u, 1.62 * u, 0.26 * u, 1.74 * u, 0.02 * u, new ColorRGBA(0.90f, 0.55f, 0.20f, 1f));   // piorko
        b.ellipse(-0.065 * u, 1.47 * u, 0.045 * u, 0.045 * u, new ColorRGBA(0.95f, 0.95f, 0.98f, 1f));   // oczy
        b.ellipse(0.065 * u, 1.47 * u, 0.045 * u, 0.045 * u, new ColorRGBA(0.95f, 0.95f, 0.98f, 1f));
        b.ellipse(-0.06 * u, 1.465 * u, 0.022 * u, 0.022 * u, dark);
        b.ellipse(0.06 * u, 1.465 * u, 0.022 * u, 0.022 * u, dark);
        b.ellipse(0, 1.40 * u, 0.03 * u, 0.04 * u, darker(skin));             // nos
        b.arc(0, 1.35 * u, 0.07 * u, 0.05 * u, Math.PI, Math.PI * 2, new ColorRGBA(0.70f, 0.38f, 0.32f, 1f));   // usmiech
        return b.build();
    }

    private Shape buildSpark(int hue) {
        B b = new B();
        double u = 0.22;
        ColorRGBA c = hsb((hue * 60) % 360, 0.85f, 1.0f);
        ColorRGBA halo = new ColorRGBA(c.r, c.g, c.b, 0.28f);
        ColorRGBA warm = lerp(c, new ColorRGBA(1f, 1f, 0.85f, 1f), 0.55f);
        ColorRGBA hot = new ColorRGBA(1f, 1f, 0.95f, 1f);

        b.ellipseGrad(0, 0, 1.05 * u, 1.05 * u, new ColorRGBA(c.r, c.g, c.b, 0f), halo);   // poswiata
        // cztery dlugie promienie + cztery krotsze na skos (gwiazda blasku)
        for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2;
            double dx = Math.cos(a), dy = Math.sin(a);
            b.tri(dx * 1.5 * u, dy * 1.5 * u, -dy * 0.16 * u, dx * 0.16 * u,
                    dy * 0.16 * u, -dx * 0.16 * u, warm);
        }
        for (int i = 0; i < 4; i++) {
            double a = Math.PI / 4 + i * Math.PI / 2;
            double dx = Math.cos(a), dy = Math.sin(a);
            b.tri(dx * 0.75 * u, dy * 0.75 * u, -dy * 0.11 * u, dx * 0.11 * u,
                    dy * 0.11 * u, -dx * 0.11 * u, c);
        }
        b.ellipseGrad(0, 0, 0.34 * u, 0.34 * u, warm, hot);      // rozzarzony rdzen
        return b.build();
    }

    private Shape buildFish(int frame) {
        B b = new B();
        double u = 0.5;
        ColorRGBA back = new ColorRGBA(0.34f, 0.46f, 0.62f, 1f);      // ciemny grzbiet
        ColorRGBA body = new ColorRGBA(0.72f, 0.78f, 0.88f, 1f);
        ColorRGBA belly = new ColorRGBA(0.94f, 0.96f, 0.98f, 1f);     // srebrny brzuch
        ColorRGBA fin = new ColorRGBA(0.55f, 0.66f, 0.82f, 0.9f);
        ColorRGBA dark = new ColorRGBA(0.10f, 0.10f, 0.15f, 1f);
        long s = 913L;
        double flick = frame == 1 ? 0.10 : (frame == 2 ? -0.10 : 0);   // machniecie ogonem

        // OGON: dwa platy z wcieciem, machaja razem z faza
        b.tri(-0.46 * u, 0, -0.92 * u, (0.34 + flick) * u, -0.62 * u, (0.05 + flick * 0.5) * u, fin);
        b.tri(-0.46 * u, 0, -0.90 * u, (-0.28 + flick) * u, -0.62 * u, (-0.03 + flick * 0.5) * u, back);
        // PLETWY: grzbietowa, brzuszna i piersiowa
        b.tri(0.02 * u, 0.24 * u, 0.18 * u, 0.46 * u, 0.32 * u, 0.20 * u, fin);
        b.tri(-0.10 * u, -0.22 * u, -0.02 * u, -0.40 * u, 0.14 * u, -0.20 * u, fin);
        // KORPUS: trzy warstwy = grzbiet, bok, brzuch (ryba lsni srebrem w locie)
        b.ellipseGrad(0, 0, 0.56 * u, 0.29 * u, back, body);
        b.ellipse(0.02 * u, -0.08 * u, 0.44 * u, 0.14 * u, belly);
        b.ellipseRot(0.10 * u, 0.10 * u, 0.30 * u, 0.07 * u, 0.18, lerp(body, belly, 0.6f));  // polysk
        b.ellipseRot(0.16 * u, -0.02 * u, 0.16 * u, 0.13 * u, 0.3, fin);                      // pletwa piersiowa
        // LUSKI: kilka lukow wzdluz boku
        for (int i = 0; i < 5; i++) {
            double lx = (-0.24 + i * 0.13) * u;
            b.arc(lx, 0.02 * u, 0.07 * u, 0.09 * u, Math.PI * 0.55, Math.PI * 1.45,
                    new ColorRGBA(back.r, back.g, back.b, 0.22f));
        }
        // GLOWA: skrzele, oko z blikiem, pyszczek
        b.arc(0.30 * u, 0, 0.13 * u, 0.20 * u, Math.PI * 0.55, Math.PI * 1.45, darker(body));  // pokrywa skrzelowa
        b.ellipse(0.36 * u, 0.07 * u, 0.075 * u, 0.075 * u, new ColorRGBA(0.96f, 0.97f, 1.0f, 1f));
        b.ellipse(0.37 * u, 0.065 * u, 0.042 * u, 0.042 * u, dark);
        b.ellipse(0.345 * u, 0.09 * u, 0.018 * u, 0.018 * u, new ColorRGBA(1f, 1f, 1f, 1f));   // blik oka
        b.line(0.52 * u, 0.02 * u, 0.56 * u, -0.02 * u, 0.03 * u, darker(body));               // pyszczek
        // krople wody strzepujace sie przy skoku
        if (frame != 0) {
            for (int i = 0; i < 3; i++) {
                double dx = (-0.3 + rnd(s, 10 + i) * 0.8) * u;
                double dy = (0.30 + rnd(s, 20 + i) * 0.35) * u * (frame == 1 ? 1 : 0.7);
                b.ellipse(dx, dy, 0.035 * u, 0.045 * u, new ColorRGBA(0.85f, 0.92f, 1.0f, 0.75f));
            }
        }
        return b.build();
    }

    private Shape buildBee(int frame, int dir8) {
        B b = new B();
        // kamera izo odwraca jedna os ekranu wzgledem swiata -> kierunek trzeba ZNEGOWAC:
        // rotacja = (2 - dir8) * 45 stopni (weryfikacja: +X i -X bez zmian, +Y/-Y odbite poprawnie)
        b.setRotation((2 - dir8) * Math.PI / 4.0);
        double u = 0.22;
        // rozlozenie skrzydel: frame 0 = V (uniesione), 1 = polplasko, 2 = pozioma linia
        double spread = frame == 0 ? 0.55 : (frame == 1 ? 0.28 : 0.0);   // kat uniesienia konca skrzydla
        ColorRGBA wing = new ColorRGBA(0.9f, 0.92f, 1.0f, 0.55f);
        ColorRGBA wingVein = new ColorRGBA(0.75f, 0.78f, 0.90f, 0.7f);
        ColorRGBA body = new ColorRGBA(1.0f, 0.85f, 0.15f, 1f);
        ColorRGBA bodyDk = new ColorRGBA(0.80f, 0.60f, 0.08f, 1f);
        ColorRGBA stripe = new ColorRGBA(0.12f, 0.10f, 0.08f, 1f);
        ColorRGBA fuzz = new ColorRGBA(1.0f, 0.95f, 0.55f, 1f);
        ColorRGBA dark = new ColorRGBA(0.05f, 0.05f, 0.06f, 1f);

        // SKRZYDLA: nasada przy tulowiu, koniec unosi sie wg spread (V -> pozioma linia).
        // Rysowane jako "linie" o grubosci elipsy skrzydla - kat steruje pozycja konca.
        double wy = 0.35 * u;                        // nasada skrzydel (barki)
        double wl = 1.05 * u;                        // dlugosc skrzydla
        double ang = Math.asin(Math.min(1.0, spread));   // kat uniesienia: V -> 0 (pozioma linia)
        double tipXr = wl * Math.cos(ang), tipYr = wl * Math.sin(ang);
        // elipsa skrzydla: srodek w polowie osi nasada->koncowka, dluga os wzdluz skrzydla, obrocona o kat
        b.ellipseRot(-0.12 * u - tipXr / 2, wy + tipYr / 2, wl * 0.55, 0.17 * u, -ang, wing);   // L (uniesione w gore-lewo)
        b.ellipseRot(0.12 * u + tipXr / 2, wy + tipYr / 2, wl * 0.55, 0.17 * u, ang, wing);     // P
        b.line(-0.12 * u, wy, -0.12 * u - tipXr, wy + tipYr, 0.03 * u, wingVein);   // zylka wzdluz osi
        b.line(0.12 * u, wy, 0.12 * u + tipXr, wy + tipYr, 0.03 * u, wingVein);

        // ODWLOK (pion, w dol): cieniowany, POZIOME paski, zadlo na dole
        double lean = 0.10 * u;   // przechyl w strone lotu: glowa do przodu, odwlok do tylu
        // ODWLOK (pion, w dol, lekko do tylu): cieniowany, POZIOME paski, zadlo na dole
        b.ellipseGrad(-lean, -0.15 * u, 0.48 * u, 0.62 * u, bodyDk, body);
        b.ellipse(0, 0.05 * u, 0.45 * u, 0.10 * u, stripe);              // paski w poprzek (poziome)
        b.ellipse(0, -0.22 * u, 0.47 * u, 0.10 * u, stripe);
        b.ellipse(0, -0.48 * u, 0.38 * u, 0.09 * u, stripe);
        b.tri(-0.08 * u, -0.72 * u, 0.08 * u, -0.72 * u, 0, -0.92 * u, stripe);   // zadlo

        // TULOW: puszysty przesmyk miedzy glowa a odwlokiem
        b.ellipseGrad(0, 0.42 * u, 0.26 * u, 0.20 * u, bodyDk, fuzz);
        // NOZKI: trzy pary na boki od tulowia
        b.line(-0.20 * u, 0.38 * u, -0.40 * u, 0.28 * u, 0.018 * u, stripe);
        b.line(0.20 * u, 0.38 * u, 0.40 * u, 0.28 * u, 0.018 * u, stripe);
        b.line(-0.22 * u, 0.26 * u, -0.44 * u, 0.12 * u, 0.018 * u, stripe);
        b.line(0.22 * u, 0.26 * u, 0.44 * u, 0.12 * u, 0.018 * u, stripe);
        b.line(-0.20 * u, 0.14 * u, -0.38 * u, -0.02 * u, 0.018 * u, stripe);
        b.line(0.20 * u, 0.14 * u, 0.38 * u, -0.02 * u, 0.018 * u, stripe);

        // GLOWA (gora): ciemna, oczy po bokach z blikiem, czulki w gore
        b.ellipseGrad(0, 0.68 * u, 0.20 * u, 0.18 * u, stripe, new ColorRGBA(0.28f, 0.24f, 0.18f, 1f));
        b.ellipse(-0.10 * u, 0.70 * u, 0.06 * u, 0.08 * u, dark);        // oczy zlozone po bokach
        b.ellipse(0.10 * u, 0.70 * u, 0.06 * u, 0.08 * u, dark);
        b.ellipse(-0.08 * u, 0.73 * u, 0.02 * u, 0.02 * u, new ColorRGBA(0.85f, 0.85f, 0.90f, 1f));   // bliki
        b.ellipse(0.12 * u, 0.73 * u, 0.02 * u, 0.02 * u, new ColorRGBA(0.85f, 0.85f, 0.90f, 1f));
        b.line(-0.06 * u, 0.84 * u, -0.14 * u, (0.98 + spread * 0.08) * u, 0.018 * u, stripe);   // czulki
        b.line(0.06 * u, 0.84 * u, 0.14 * u, (0.98 + spread * 0.08) * u, 0.018 * u, stripe);
        return b.build();
    }

    private Shape buildBird(int frame) {
        B b = new B();
        double u = 0.3;
        ColorRGBA dark = new ColorRGBA(0.10f, 0.10f, 0.16f, 1f);
        ColorRGBA body = new ColorRGBA(0.17f, 0.17f, 0.24f, 1f);
        ColorRGBA belly = new ColorRGBA(0.38f, 0.39f, 0.47f, 1f);
        ColorRGBA beak = new ColorRGBA(0.88f, 0.66f, 0.22f, 1f);
        double flap = frame == 1 ? 1.0 : (frame == 2 ? -0.55 : 0.2);   // 1 = zamach w gore, -1 = w dol

        // SKRZYDLO DALSZE (pod tulowiem, ciemniejsze i plytsze - glebia)
        wing(b, 0.02 * u, 0.02 * u, -0.42 * u, (0.14 + 0.42 * flap) * u, 0.12 * u, dark);
        // OGON: rozwidlony, unosi sie przy zamachu
        b.tri(-0.30 * u, 0.03 * u, -0.86 * u, (0.20 - 0.05 * flap) * u, -0.58 * u, -0.02 * u, body);
        b.tri(-0.30 * u, -0.03 * u, -0.84 * u, (-0.10 - 0.05 * flap) * u, -0.56 * u, 0.03 * u, dark);
        // TULOW: wrzecionowaty, z jasniejszym brzuchem
        b.ellipseGrad(0, 0, 0.44 * u, 0.19 * u, dark, body);
        b.ellipse(0.02 * u, -0.05 * u, 0.28 * u, 0.08 * u, belly);
        // GLOWA, dziob, oko
        b.ellipseGrad(0.42 * u, 0.09 * u, 0.16 * u, 0.145 * u, dark, body);
        b.tri(0.56 * u, 0.11 * u, 0.78 * u, 0.05 * u, 0.56 * u, 0.02 * u, beak);
        b.ellipse(0.48 * u, 0.13 * u, 0.03 * u, 0.03 * u, new ColorRGBA(0.92f, 0.93f, 0.97f, 1f));
        // SKRZYDLO BLIZSZE (nad tulowiem, pelny zamach)
        wing(b, 0.04 * u, 0.05 * u, -0.50 * u, (0.20 + 0.62 * flap) * u, 0.15 * u, body);
        return b.build();
    }

    /**
     * Skrzydlo jako obrocona elipsa od barku do konca lotek - kat liczony z
     * pozycji konca.
     */
    private void wing(B b, double shX, double shY, double tipX, double tipY, double w, ColorRGBA c) {
        double a = Math.atan2(tipY - shY, tipX - shX);
        double len = Math.hypot(tipX - shX, tipY - shY);
        b.ellipseRot((shX + tipX) * 0.5, (shY + tipY) * 0.5, len * 0.55, w, a, c);
    }

    private Shape buildCrown() {
        B b = new B();
        ColorRGBA gold = new ColorRGBA(1.0f, 0.85f, 0.2f, 1f);
        double u = 0.32;
        b.rectGrad(-0.6 * u, 0, 1.2 * u, 0.3 * u, darker(gold), gold);
        b.tri(-0.6 * u, 0.3 * u, -0.4 * u, 0.3 * u, -0.5 * u, 0.75 * u, gold);
        b.tri(-0.1 * u, 0.3 * u, 0.1 * u, 0.3 * u, 0, 0.85 * u, gold);
        b.tri(0.4 * u, 0.3 * u, 0.6 * u, 0.3 * u, 0.5 * u, 0.75 * u, gold);
        b.ellipse(0, 0.5 * u, 0.1 * u, 0.15 * u, new ColorRGBA(0.9f, 0.2f, 0.3f, 1f));
        b.ellipse(-0.025 * u, 0.56 * u, 0.03 * u, 0.04 * u, new ColorRGBA(1f, 0.6f, 0.65f, 1f));    // blik rubinu
        b.ellipse(-0.5 * u, 0.42 * u, 0.05 * u, 0.07 * u, new ColorRGBA(0.25f, 0.55f, 0.95f, 1f));  // szafir
        b.ellipse(0.5 * u, 0.42 * u, 0.05 * u, 0.07 * u, new ColorRGBA(0.20f, 0.75f, 0.40f, 1f));   // szmaragd
        b.ellipse(-0.5 * u, 0.72 * u, 0.035 * u, 0.035 * u, new ColorRGBA(1f, 0.97f, 0.85f, 1f));   // perly na zebach
        b.ellipse(0.5 * u, 0.72 * u, 0.035 * u, 0.035 * u, new ColorRGBA(1f, 0.97f, 0.85f, 1f));
        return b.build();
    }

    private Shape buildSickMarker() {
        B b = new B();
        double u = 0.28;
        ColorRGBA fume = new ColorRGBA(0.55f, 0.78f, 0.32f, 0.42f);   // opary zarazy
        ColorRGBA bone = new ColorRGBA(0.92f, 0.94f, 0.86f, 0.95f);
        ColorRGBA boneDk = new ColorRGBA(0.62f, 0.66f, 0.55f, 0.95f);
        ColorRGBA hollow = new ColorRGBA(0.12f, 0.16f, 0.10f, 1f);

        // chorobliwe opary wokol znaku
        b.ellipse(-0.42 * u, 0.10 * u, 0.34 * u, 0.26 * u, fume);
        b.ellipse(0.44 * u, 0.18 * u, 0.30 * u, 0.24 * u, fume);
        b.ellipse(0.02 * u, 0.46 * u, 0.28 * u, 0.22 * u, fume);
        // czaszka: czytelny symbol choroby nawet z dystansu
        b.ellipseGrad(0, 0.16 * u, 0.40 * u, 0.36 * u, boneDk, bone);        // czaszka
        b.rect(-0.20 * u, -0.20 * u, 0.40 * u, 0.22 * u, bone);              // zuchwa
        b.line(-0.10 * u, -0.20 * u, -0.10 * u, 0.02 * u, 0.04 * u, boneDk); // zeby
        b.line(0.10 * u, -0.20 * u, 0.10 * u, 0.02 * u, 0.04 * u, boneDk);
        b.ellipse(-0.16 * u, 0.20 * u, 0.13 * u, 0.15 * u, hollow);          // oczodoly
        b.ellipse(0.16 * u, 0.20 * u, 0.13 * u, 0.15 * u, hollow);
        b.tri(-0.06 * u, 0.02 * u, 0.06 * u, 0.02 * u, 0, 0.14 * u, hollow); // otwor nosowy
        b.ellipse(-0.24 * u, 0.34 * u, 0.14 * u, 0.10 * u,
                new ColorRGBA(1f, 1f, 0.96f, 0.8f));                          // blik na czole
        return b.build();
    }

    private Shape buildFlag(int group, int frame) {
        B b = new B();
        ColorRGBA pole = new ColorRGBA(0.35f, 0.25f, 0.15f, 1f);
        ColorRGBA banner = hsb((group * 67 + 20) % 360, 0.9f, 0.95f);
        double wave = frame == 1 ? 0.14 : (frame == 2 ? -0.14 : 0);
        b.rectGrad(-0.04, 0, 0.08, 1.4, darker(pole), pole);
        b.ellipse(0, 1.44, 0.06, 0.06, new ColorRGBA(0.85f, 0.72f, 0.30f, 1f));   // zlota galka
        // proporzec z dwoch trojkatow: gorny jasny, dolny w cieniu (bryla tkaniny, bez podszewki-prostokata)
        b.tri(0.04, 1.4, 0.04, 1.12, 0.75, 1.12 + wave, banner);                  // gorna polowa
        b.tri(0.04, 1.12, 0.04, 0.85, 0.75, 1.12 + wave, darker(banner));         // dolna polowa (cien)
        b.tri(0.04, 1.4, 0.04, 1.18, 0.30, 1.27 + wave * 0.5, lerp(banner, new ColorRGBA(1f, 1f, 1f, 1f), 0.30f));  // swiatlo przy drzewcu
        b.ellipse(0.26, 1.14 + wave * 0.4, 0.065, 0.065, darker(darker(banner)));  // godlo osady
        return b.build();
    }

    // ---------- detale budynkow (okna, dym) ----------
    /**
     * Okno z drewniana rama, cieplym swiatlem, szprosami i parapetem.
     */
    private void hutWindow(B b, double x, double y, double w, double h) {
        ColorRGBA fr = new ColorRGBA(0.35f, 0.22f, 0.12f, 1f); // Ciemniejsza rama
        ColorRGBA sill = new ColorRGBA(0.25f, 0.15f, 0.08f, 1f); // Parapet

        // Rama i cień wewnętrzny
        b.rect(x - 0.035, y - 0.035, w + 0.07, h + 0.07, darker(fr));
        b.rect(x - 0.02, y - 0.02, w + 0.04, h + 0.04, fr);

        // Ciepłe światło z gradientem (imitacja blasku)
        b.rectGrad(x, y, w, h, new ColorRGBA(0.9f, 0.5f, 0.1f, 1f), new ColorRGBA(1.0f, 0.95f, 0.7f, 1f));

        // Szprosy
        b.line(x + w / 2, y, x + w / 2, y + h, 0.015, fr);
        b.line(x, y + h / 2, x + w, y + h / 2, 0.015, fr);

        // Parapet (dodaje głębi 3D)
        b.rect(x - 0.06, y - 0.06, w + 0.12, 0.04, sill);
    }

    /**
     * Klebki dymu unoszace sie z punktu (x,y); frame przesuwa faze (animacja).
     * Z polprzezroczystoscia zanikajaca ku gorze.
     */
    private void smoke(B b, double x, double y, int frame) {
        double phase = frame / 3.0;
        for (int i = 0; i < 5; i++) {
            double t = (i + phase) % 5.0;
            double py = y + 0.05 + t * 0.26;
            double px = x + Math.sin((t + i) * 1.8) * 0.09 + t * 0.04;   // dym znosi wiatr
            double pr = 0.05 + t * 0.065;                                 // klab pecznieje wznoszac sie

            float fade = Math.max(0f, 1f - (float) (t / 5.0));
            // fade STEROWAL KOLOREM: dym ciemnial zamiast rzednac - teraz gasnie tylko alfa
            ColorRGBA core = new ColorRGBA(0.46f, 0.46f, 0.50f, 0.55f * fade);
            ColorRGBA edge = new ColorRGBA(0.62f, 0.62f, 0.66f, 0.22f * fade);
            ColorRGBA lit = new ColorRGBA(0.88f, 0.88f, 0.90f, 0.40f * fade);

            b.ellipseGrad(px, py, pr, pr * 0.85, edge, core);                     // miekka kula
            b.ellipse(px + pr * 0.55, py + pr * 0.20, pr * 0.55, pr * 0.48, core); // drugi plat = klebiasty obrys
            b.ellipse(px - pr * 0.30, py + pr * 0.30, pr * 0.42, pr * 0.32, lit);  // swiatlo gora-lewo
        }
    }

    /**
     * Segment palisady: level 1-2 = rzadkie kolki, 3+ = ostrokol z poprzeczka.
     */
    public Shape palisade(int level, long seed) {
        int lv = Math.max(1, Math.min(5, level));
        return cache.computeIfAbsent("palisade_" + lv + "_" + (seed & 3),
                k -> buildPalisade(lv, seed));
    }

    private Shape buildBuilding(Building.Type type, long seed, boolean finished, int frame, boolean ruined) {
        B b = new B();
        double z = 0.16;
        double wWall = z * (10 + 6 * rnd(seed, 1));
        double hWall = z * (7 + 4 * rnd(seed, 2));

        // Podstawowy cień pod budynkiem (Ambient Occlusion)
        ColorRGBA groundShadow = new ColorRGBA(0.1f, 0.1f, 0.1f, 0.3f);
        b.ellipse(0, 0, wWall * 0.8, 0.15, groundShadow);

        if (ruined) {
            ColorRGBA stone = new ColorRGBA(0.45f, 0.44f, 0.42f, 1f);
            ColorRGBA wood = new ColorRGBA(0.25f, 0.20f, 0.15f, 1f);
            ColorRGBA ash = new ColorRGBA(0.2f, 0.2f, 0.2f, 1f);

            // Rumowisko i ślady ognia
            b.ellipse(0, 0.05, wWall * 0.4, 0.2, ash);
            b.ellipse(-wWall * 0.25, 0.10, wWall * 0.32, 0.16, darker(stone));
            b.ellipse(wWall * 0.15, 0.08, wWall * 0.28, 0.13, stone);
            b.ellipse(0, 0.15, wWall * 0.22, 0.11, darker(stone));
            b.ellipse(-wWall * 0.1, 0.05, 0.1, 0.05, stone);
            b.ellipse(wWall * 0.3, 0.02, 0.08, 0.04, darker(stone));

            b.line(-wWall * 0.35, 0, -wWall * 0.05, hWall * 0.55, 0.06, wood);
            b.line(wWall * 0.30, 0, wWall * 0.10, hWall * 0.42, 0.06, darker(wood));
            b.line(-wWall * 0.10, hWall * 0.50, wWall * 0.28, hWall * 0.30, 0.05, wood);
            if (rnd(seed, 3) < 0.6) {
                b.line(-wWall * 0.45, 0, -wWall * 0.45, hWall * 0.35, 0.05, darker(wood));
                b.line(wWall * 0.4, 0, wWall * 0.2, hWall * 0.2, 0.04, wood);
            }
            return b.build();
        }

        if (!finished) {
            ColorRGBA wood = new ColorRGBA(0.55f, 0.40f, 0.25f, 1f);
            ColorRGBA rope = new ColorRGBA(0.8f, 0.7f, 0.5f, 1f);

            // Szkielet konstrukcyjny z rusztowaniem
            b.line(-wWall / 2, 0, -wWall / 2, hWall, 0.07, darker(wood));
            b.line(wWall / 2, 0, wWall / 2, hWall, 0.07, darker(wood));
            b.line(-wWall / 2, hWall, wWall / 2, hWall, 0.07, wood);
            b.line(-wWall / 2, hWall * 0.5, wWall / 2, hWall * 0.5, 0.06, wood);
            b.line(-wWall / 2, 0, 0, hWall * 0.5, 0.05, wood);

            // Węzły z liny
            b.ellipse(-wWall / 2, hWall * 0.5, 0.04, 0.06, rope);
            b.ellipse(wWall / 2, hWall * 0.5, 0.04, 0.06, rope);
            return b.build();
        }

        switch (type) {
            case GRANARY -> {
                double gw = wWall * 1.4, gh = hWall * 1.1;
                ColorRGBA post = new ColorRGBA(0.4f, 0.25f, 0.15f, 1f);
                ColorRGBA roofCol = new ColorRGBA(0.6f, 0.3f, 0.15f, 1f);

                // Filary nośne (podniesiona podłoga)
                b.line(-gw * 0.4, 0, -gw * 0.4, gh * 0.3, 0.08, post);
                b.line(gw * 0.4, 0, gw * 0.4, gh * 0.3, 0.08, post);
                b.line(0, 0, 0, gh * 0.3, 0.08, darker(post));

                // Korpus
                b.rectGrad(-gw / 2, gh * 0.3, gw, gh * 0.7, new ColorRGBA(0.7f, 0.5f, 0.25f, 1f), new ColorRGBA(0.9f, 0.75f, 0.45f, 1f));
                b.line(-gw * 0.3, gh * 0.3, -gw * 0.3, gh, 0.02, darker(post));
                b.line(gw * 0.3, gh * 0.3, gw * 0.3, gh, 0.02, darker(post));

                // Dach
                b.tri(-gw * 0.6, gh, 0, gh + z * 8, gw * 0.6, gh, roofCol);
                b.tri(-gw * 0.6, gh, 0, gh + z * 3, gw * 0.6, gh, darker(roofCol));

                // Worki
                ColorRGBA sack = new ColorRGBA(0.65f, 0.55f, 0.35f, 1f);
                b.ellipse(-gw * 0.2, gh * 0.4, gw * 0.15, gh * 0.18, darker(sack));
                b.ellipse(-gw * 0.1, gh * 0.45, gw * 0.14, gh * 0.15, sack);
                b.ellipse(gw * 0.15, gh * 0.42, gw * 0.14, gh * 0.16, sack);
                b.ellipse(gw * 0.25, gh * 0.38, gw * 0.12, gh * 0.14, darker(sack));
            }
            case HEALER -> {
                b.rectGrad(-wWall / 2, 0, wWall, hWall, new ColorRGBA(0.45f, 0.35f, 0.2f, 1f), new ColorRGBA(0.75f, 0.65f, 0.45f, 1f));
                b.tri(-wWall / 2 - 0.3, hWall, 0, hWall + z * 7, wWall / 2 + 0.3, hWall, new ColorRGBA(0.3f, 0.6f, 0.25f, 1f));

                // Pnącza
                ColorRGBA herb = new ColorRGBA(0.2f, 0.7f, 0.2f, 1f);
                b.line(-wWall * 0.4, hWall * 0.8, -wWall * 0.4, hWall * 0.3, 0.03, herb);
                b.line(-wWall * 0.3, hWall * 0.9, -wWall * 0.3, hWall * 0.4, 0.04, darker(herb));
                b.line(wWall * 0.35, hWall * 0.8, wWall * 0.35, hWall * 0.2, 0.03, herb);

                // Stół z eliksirami
                b.rect(-0.2, hWall * 0.2, 0.4, 0.05, new ColorRGBA(0.3f, 0.2f, 0.1f, 1f));
                b.ellipse(-0.1, hWall * 0.25, 0.04, 0.06, new ColorRGBA(0.9f, 0.2f, 0.2f, 1f));
                b.ellipse(0.05, hWall * 0.25, 0.03, 0.08, new ColorRGBA(0.2f, 0.4f, 0.9f, 1f));

                // Symbol uzdrowiciela
                b.rect(-0.02, hWall * 0.6, 0.04, 0.15, new ColorRGBA(1f, 1f, 1f, 0.8f));
                b.rect(-0.07, hWall * 0.65, 0.14, 0.04, new ColorRGBA(1f, 1f, 1f, 0.8f));
            }
            case PEN -> {
                double pw = wWall * 1.8, ph = hWall * 0.5;
                ColorRGBA wood = new ColorRGBA(0.5f, 0.35f, 0.2f, 1f);
                ColorRGBA mud = new ColorRGBA(0.3f, 0.2f, 0.1f, 1f);

                // Błoto i koryto
                b.ellipse(0, ph * 0.3, pw * 0.45, ph * 0.4, mud);
                b.rect(-pw * 0.3, 0.05, pw * 0.2, 0.15, darker(wood));
                b.rect(-pw * 0.28, 0.1, pw * 0.16, 0.08, new ColorRGBA(0.3f, 0.6f, 0.9f, 1f));

                // Płot i zwierzęta
                b.line(-pw / 2, ph * 0.7, pw / 2, ph * 0.7, 0.04, darker(wood));
                ColorRGBA animalCol = new ColorRGBA(0.8f, 0.75f, 0.7f, 1f);
                b.ellipse(pw * 0.1, ph * 0.4, 0.15, 0.1, animalCol);
                b.ellipse(pw * 0.25, ph * 0.5, 0.12, 0.08, animalCol);

                b.line(-pw / 2, 0.1, pw / 2, 0.1, 0.06, wood);
                b.line(-pw / 2, ph, pw / 2, ph, 0.05, wood);
                for (int i = 0; i <= 5; i++) {
                    double fx = -pw / 2 + i * (pw / 5);
                    double tilt = (i % 2 == 0) ? 0.02 : -0.02;
                    b.line(fx, 0, fx + tilt, ph + 0.2, 0.06, wood);
                }
            }
            case BONFIRE -> {
                double r = wWall * 0.5;
                ColorRGBA log = new ColorRGBA(0.5f, 0.35f, 0.2f, 1f);
                b.line(-r, 0, r, 0.25, 0.07, log);
                b.line(-r, 0.25, r, 0, 0.07, log);
                double fl = frame == 1 ? 1.15 : (frame == 2 ? 0.88 : 1.0);   // migotanie plomienia
                double lean = frame == 1 ? 0.05 : (frame == 2 ? -0.05 : 0);
                b.tri(-r * 0.5, 0.2, lean, hWall * 0.9 * fl, r * 0.5, 0.2, new ColorRGBA(1.0f, 0.8f, 0.1f, 1f));
                b.tri(-r * 0.3, 0.2, lean * 1.6, hWall * 0.6 * fl, r * 0.3, 0.2, new ColorRGBA(1.0f, 0.4f, 0.0f, 1f));
                if (frame == 1) {
                    b.ellipse(lean + r * 0.15, hWall * 0.95, 0.03, 0.03, new ColorRGBA(1.0f, 0.7f, 0.2f, 1f)); // iskra
                }
                smoke(b, lean, hWall * 0.9 * fl, frame);
            }
            case WELL -> {
                double ww = wWall * 0.7, wh = hWall * 0.5;
                ColorRGBA stoneBase = new ColorRGBA(0.5f, 0.5f, 0.55f, 1f);
                ColorRGBA wood = new ColorRGBA(0.45f, 0.3f, 0.2f, 1f);

                b.rectGrad(-ww / 2, 0, ww, wh, darker(stoneBase), stoneBase);
                b.line(-ww / 2, wh * 0.33, ww / 2, wh * 0.33, 0.02, darker(stoneBase));
                b.line(-ww / 2, wh * 0.66, ww / 2, wh * 0.66, 0.02, darker(stoneBase));

                b.ellipse(0, wh, ww * 0.5, ww * 0.2, new ColorRGBA(0.1f, 0.3f, 0.6f, 1f));

                b.line(-ww * 0.45, wh * 0.5, -ww * 0.45, hWall * 1.4, 0.07, wood);
                b.line(ww * 0.45, wh * 0.5, ww * 0.45, hWall * 1.4, 0.07, wood);

                b.line(-ww * 0.45, hWall * 0.9, ww * 0.45, hWall * 0.9, 0.08, darker(wood));
                b.ellipse(ww * 0.55, hWall * 0.9, 0.06, 0.15, wood);
                b.line(0, hWall * 0.9, 0, wh + 0.1, 0.02, new ColorRGBA(0.8f, 0.8f, 0.8f, 1f));
                b.rect(-0.1, wh, 0.2, 0.15, wood);

                b.tri(-ww * 0.7, hWall * 1.3, 0, hWall * 1.75, ww * 0.7, hWall * 1.3, new ColorRGBA(0.7f, 0.3f, 0.2f, 1f));
                b.tri(-ww * 0.7, hWall * 1.3, 0, hWall * 1.45, ww * 0.7, hWall * 1.3, darker(new ColorRGBA(0.7f, 0.3f, 0.2f, 1f)));
            }
            case MILL -> {
                double tw = wWall * 0.7, th = hWall * 1.6;
                ColorRGBA wallDark = new ColorRGBA(0.7f, 0.65f, 0.5f, 1f);
                ColorRGBA wallLight = new ColorRGBA(0.9f, 0.85f, 0.7f, 1f);
                ColorRGBA roofCol = new ColorRGBA(0.6f, 0.25f, 0.15f, 1f);

                b.rectGrad(-tw * 0.6, 0, tw * 1.2, th * 0.15, darker(wallDark), wallDark);

                b.tri(-tw / 2, th * 0.15, tw / 2, th * 0.15, tw * 0.35, th, wallDark);
                b.tri(-tw / 2, th * 0.15, tw * 0.35, th, -tw * 0.35, th, wallLight);

                b.rect(-tw * 0.15, th * 0.15, tw * 0.3, th * 0.2, new ColorRGBA(0.3f, 0.2f, 0.1f, 1f));
                hutWindow(b, -0.05, th * 0.5, 0.1, 0.15);

                b.tri(-tw * 0.45, th, 0, th + th * 0.25, tw * 0.45, th, roofCol);

                double hubY = th * 0.95, bl = tw * 1.1;
                double ang = frame * (Math.PI / 6);
                ColorRGBA blade = new ColorRGBA(0.4f, 0.25f, 0.15f, 1f);
                ColorRGBA sail = new ColorRGBA(0.85f, 0.85f, 0.8f, 0.9f);

                for (int k = 0; k < 4; k++) {
                    double a = ang + k * Math.PI / 2;
                    double dx = Math.cos(a) * bl;
                    double dy = Math.sin(a) * bl;

                    b.line(0, hubY, dx, hubY + dy, 0.05, blade);
                    double sx = Math.cos(a - 0.2) * bl * 0.9;
                    double sy = Math.sin(a - 0.2) * bl * 0.9;
                    b.line(dx * 0.2, hubY + dy * 0.2, sx, hubY + sy, 0.15, sail);
                }
                b.ellipse(0, hubY, tw * 0.15, tw * 0.15, darker(blade));
                b.ellipse(0, hubY, tw * 0.08, tw * 0.08, new ColorRGBA(0.2f, 0.2f, 0.2f, 1f));
            }
            case BAKERY -> {
                b.rectGrad(-wWall / 2, 0, wWall, hWall, new ColorRGBA(0.5f, 0.35f, 0.2f, 1f), new ColorRGBA(0.8f, 0.6f, 0.35f, 1f));
                b.tri(-wWall / 2 - 0.3, hWall, 0, hWall + z * 6, wWall / 2 + 0.3, hWall, new ColorRGBA(0.7f, 0.25f, 0.15f, 1f));

                b.rect(wWall * 0.15, 0, wWall * 0.25, hWall * 0.6, new ColorRGBA(0.25f, 0.15f, 0.1f, 1f));

                b.rectGrad(-wWall * 0.4, 0, wWall * 0.4, hWall * 0.5, darker(new ColorRGBA(0.6f, 0.5f, 0.45f, 1f)), new ColorRGBA(0.6f, 0.5f, 0.45f, 1f));
                b.ellipse(-wWall * 0.2, hWall * 0.5, wWall * 0.2, wWall * 0.15, new ColorRGBA(0.6f, 0.5f, 0.45f, 1f));

                b.ellipse(-wWall * 0.2, hWall * 0.2, wWall * 0.12, wWall * 0.1, new ColorRGBA(0.1f, 0.1f, 0.1f, 1f));
                b.ellipse(-wWall * 0.2, hWall * 0.18, wWall * 0.08, wWall * 0.05, new ColorRGBA(1.0f, 0.4f, 0.0f, 1f));

                b.rect(-wWall * 0.1, hWall * 0.4, wWall * 0.25, 0.05, new ColorRGBA(0.4f, 0.25f, 0.15f, 1f));
                ColorRGBA bread = new ColorRGBA(0.9f, 0.6f, 0.2f, 1f);
                b.ellipse(-wWall * 0.05, hWall * 0.45, 0.06, 0.04, bread);
                b.ellipse(0.05, hWall * 0.45, 0.06, 0.04, bread);

                b.rect(-wWall * 0.3, hWall * 0.5, 0.2, hWall * 0.8, new ColorRGBA(0.5f, 0.45f, 0.4f, 1f));
                smoke(b, -wWall * 0.2, hWall * 1.35, frame);
            }
            case FORGE -> {
                b.rectGrad(-wWall / 2, 0, wWall, hWall, new ColorRGBA(0.35f, 0.35f, 0.35f, 1f), new ColorRGBA(0.55f, 0.55f, 0.55f, 1f));
                b.tri(-wWall / 2 - 0.3, hWall, 0, hWall + z * 5, wWall / 2 + 0.3, hWall, new ColorRGBA(0.4f, 0.25f, 0.2f, 1f));

                b.rectGrad(-wWall * 0.45, 0, wWall * 0.4, hWall * 0.6, darker(new ColorRGBA(0.3f, 0.3f, 0.3f, 1f)), new ColorRGBA(0.4f, 0.4f, 0.4f, 1f));
                b.rect(-wWall * 0.35, hWall * 0.1, wWall * 0.2, hWall * 0.3, new ColorRGBA(0.1f, 0.1f, 0.1f, 1f));

                double glow = frame % 2 == 0 ? 1.0 : 0.8;
                b.ellipse(-wWall * 0.25, hWall * 0.2, 0.08, 0.1, new ColorRGBA(1.0f * (float) glow, 0.3f, 0.0f, 1f));

                b.line(0, hWall * 0.6, wWall * 0.4, hWall * 0.4, 0.05, new ColorRGBA(0.3f, 0.2f, 0.1f, 1f));
                b.line(wWall * 0.4, 0, wWall * 0.4, hWall * 0.4, 0.04, new ColorRGBA(0.3f, 0.2f, 0.1f, 1f));
                b.rect(wWall * 0.1, 0.1, 0.15, 0.25, new ColorRGBA(0.2f, 0.2f, 0.2f, 1f));
                b.rect(wWall * 0.08, 0.35, 0.19, 0.1, new ColorRGBA(0.5f, 0.55f, 0.6f, 1f));

                b.rect(-wWall * 0.35, hWall * 0.6, 0.2, hWall * 0.6, new ColorRGBA(0.3f, 0.3f, 0.3f, 1f));
                smoke(b, -wWall * 0.25, hWall * 1.2, frame);
            }
            case SHRINE -> {
                // Poszerzona podstawa i gradient bryły
                b.rectGrad(-wWall * 0.35, 0, wWall * 0.7, hWall * 1.1, new ColorRGBA(0.6f, 0.6f, 0.65f, 1f), new ColorRGBA(0.85f, 0.85f, 0.9f, 1f));

                // Kamienne filary
                ColorRGBA pillar = new ColorRGBA(0.5f, 0.5f, 0.55f, 1f);
                b.line(-wWall * 0.3, 0, -wWall * 0.3, hWall * 1.1, 0.08, pillar);
                b.line(wWall * 0.3, 0, wWall * 0.3, hWall * 1.1, 0.08, pillar);

                // Dach - cień i frontowa warstwa
                ColorRGBA shrineRoof = new ColorRGBA(0.4f, 0.3f, 0.6f, 1f);
                b.tri(-wWall * 0.45, hWall * 1.1, 0, hWall * 1.45, wWall * 0.45, hWall * 1.1, shrineRoof);
                b.tri(-wWall * 0.45, hWall * 1.1, 0, hWall * 1.25, wWall * 0.45, hWall * 1.1, darker(shrineRoof));

                // Święty, świecący artefakt/rozeta
                b.ellipse(0, hWall * 0.7, wWall * 0.18, wWall * 0.18, darker(new ColorRGBA(1.0f, 0.85f, 0.2f, 1f)));
                b.ellipse(0, hWall * 0.7, wWall * 0.12, wWall * 0.12, new ColorRGBA(1.0f, 0.95f, 0.5f, 1f));
            }
            case LIBRARY -> {
                // Bryła z gradientem
                b.rectGrad(-wWall / 2, 0, wWall, hWall, new ColorRGBA(0.55f, 0.5f, 0.4f, 1f), new ColorRGBA(0.85f, 0.8f, 0.65f, 1f));

                // Ciemniejsza podmurówka (cokół)
                b.rect(-wWall * 0.55, 0, wWall * 1.1, 0.15, darker(new ColorRGBA(0.5f, 0.45f, 0.35f, 1f)));

                // Półkolumny
                ColorRGBA col = new ColorRGBA(0.85f, 0.8f, 0.75f, 1f);
                b.rect(-wWall * 0.45, 0.15, wWall * 0.15, hWall - 0.15, col);
                b.rect(-wWall * 0.075, 0.15, wWall * 0.15, hWall - 0.15, col);
                b.rect(wWall * 0.3, 0.15, wWall * 0.15, hWall - 0.15, col);

                // Dach biblioteki
                b.tri(-wWall / 2 - 0.35, hWall, 0, hWall + hWall * 0.35, wWall / 2 + 0.35, hWall, new ColorRGBA(0.4f, 0.25f, 0.15f, 1f));

                // Okna z widocznymi regałami/księgami
                b.rect(-wWall * 0.25, hWall * 0.3, wWall * 0.12, hWall * 0.35, new ColorRGBA(0.2f, 0.15f, 0.1f, 1f)); // Wnętrze okna
                b.rect(-wWall * 0.22, hWall * 0.35, wWall * 0.04, hWall * 0.15, new ColorRGBA(0.9f, 0.8f, 0.6f, 1f)); // Zwoje
                b.rect(-wWall * 0.17, hWall * 0.38, wWall * 0.03, hWall * 0.12, new ColorRGBA(0.7f, 0.3f, 0.2f, 1f)); // Księga
            }
            case MONUMENT -> {
                ColorRGBA stone = new ColorRGBA(0.6f, 0.6f, 0.65f, 1f);

                // Stopniowana, cieniowana podstawa
                b.rectGrad(-wWall * 0.4, 0, wWall * 0.8, hWall * 0.15, darker(stone), stone);
                b.rectGrad(-wWall * 0.3, hWall * 0.15, wWall * 0.6, hWall * 0.15, darker(stone), stone);

                // Strzelisty, gradientowy obelisk
                b.tri(-wWall * 0.25, hWall * 0.3, wWall * 0.25, hWall * 0.3, 0, hWall * 2.5, new ColorRGBA(0.75f, 0.75f, 0.8f, 1f));
                b.tri(-wWall * 0.25, hWall * 0.3, 0, hWall * 2.5, -wWall * 0.08, hWall * 2.5, new ColorRGBA(0.9f, 0.9f, 0.95f, 1f)); // Krawędź boczna (światło)

                // Świecący, złoty szczyt
                b.tri(-wWall * 0.15, hWall * 2.3, 0, hWall * 2.9, wWall * 0.15, hWall * 2.3, new ColorRGBA(1.0f, 0.85f, 0.2f, 1f));
                b.ellipse(0, hWall * 2.5, 0.12, 0.12, new ColorRGBA(1.0f, 0.95f, 0.6f, 1f)); // Błysk centralny
            }
            case WORKSHOP -> {
                ColorRGBA woodBg = new ColorRGBA(0.45f, 0.3f, 0.15f, 1f);
                b.rectGrad(-wWall / 2, 0, wWall, hWall, woodBg, new ColorRGBA(0.75f, 0.5f, 0.3f, 1f));

                // Ciężka rama konstrukcyjna
                b.line(-wWall / 2, 0, -wWall / 2, hWall, 0.08, darker(woodBg));
                b.line(wWall / 2, 0, wWall / 2, hWall, 0.08, darker(woodBg));
                b.line(wWall * 0.1, 0, wWall * 0.1, hWall * 0.8, 0.06, darker(woodBg));
                b.line(wWall * 0.45, 0, wWall * 0.45, hWall * 0.8, 0.06, darker(woodBg));
                b.line(wWall * 0.1, hWall * 0.8, wWall * 0.45, hWall * 0.8, 0.06, darker(woodBg));

                // Zadaszenie strefy roboczej z boku
                b.tri(-wWall * 0.5, hWall * 0.75, wWall * 0.05, hWall * 0.75, -wWall * 0.25, hWall * 0.95, new ColorRGBA(0.7f, 0.3f, 0.3f, 1f));

                // Stół warsztatowy
                b.rect(-wWall * 0.4, hWall * 0.2, wWall * 0.35, 0.1, new ColorRGBA(0.3f, 0.2f, 0.1f, 1f));

                // Narzędzia, koła zębate w warsztacie
                b.ellipse(-wWall * 0.25, hWall * 0.45, 0.12, 0.12, new ColorRGBA(0.4f, 0.4f, 0.45f, 1f));
                b.ellipse(-wWall * 0.25, hWall * 0.45, 0.05, 0.05, new ColorRGBA(0.2f, 0.2f, 0.2f, 1f)); // Oś

                // Dach warsztatu
                b.tri(-wWall / 2 - 0.35, hWall, 0, hWall + 0.16 * 6, wWall / 2 + 0.35, hWall, new ColorRGBA(0.4f, 0.2f, 0.15f, 1f));
            }
            case TOWNHALL -> {
                ColorRGBA stone = new ColorRGBA(0.65f, 0.65f, 0.7f, 1f);
                ColorRGBA stoneShadow = darker(stone);
                ColorRGBA wood = new ColorRGBA(0.3f, 0.2f, 0.15f, 1f);
                ColorRGBA roofCol = new ColorRGBA(0.25f, 0.4f, 0.6f, 1f);
                ColorRGBA gold = new ColorRGBA(0.9f, 0.8f, 0.2f, 1f);

                float w = (float) (wWall * 1.0);
                float h = (float) (hWall * 1.3);

                b.rect(-w * 0.3f, 0, w * 0.6f, h * 0.05f, stoneShadow);
                b.rect(-w * 0.2f, h * 0.05f, w * 0.4f, h * 0.05f, stone);

                b.rectGrad(-w * 0.5f, h * 0.1f, w, h * 0.5f, stoneShadow, stone);
                b.rectGrad(-w * 0.25f, h * 0.6f, w * 0.5f, h * 0.3f, stoneShadow, stone);

                b.ellipse(0, h * 0.75f, 0.15, 0.15, wood);
                b.ellipse(0, h * 0.75f, 0.12, 0.12, gold);

                b.tri(-w * 0.3f, h * 0.9f, w * 0.3f, h * 0.9f, 0, h * 1.2f, roofCol);
                b.rect(-0.02f, h * 1.2f, 0.04f, h * 0.15f, gold);
                b.tri(0.02f, h * 1.25f, 0.02f, h * 1.3f, 0.15f, h * 1.275f, new ColorRGBA(0.8f, 0.1f, 0.1f, 1f));

                b.tri(-w * 0.55f, h * 0.6f, -w * 0.25f, h * 0.8f, -w * 0.25f, h * 0.6f, roofCol);
                b.tri(w * 0.55f, h * 0.6f, w * 0.25f, h * 0.8f, w * 0.25f, h * 0.6f, roofCol);

                b.rect(-w * 0.12f, h * 0.1f, w * 0.24f, h * 0.25f, wood);
                b.ellipse(0, h * 0.35f, w * 0.12f, w * 0.12f, wood);

                hutWindow(b, -w * 0.4f, h * 0.25f, 0.2, 0.3);
                hutWindow(b, w * 0.2f, h * 0.25f, 0.2, 0.3);

                b.line(-w * 0.45f, h * 0.1f, -w * 0.45f, h * 0.6f, 0.06f, stone);
                b.line(w * 0.45f, h * 0.1f, w * 0.45f, h * 0.6f, 0.06f, stone);
            }
            case TAVERN -> {
                ColorRGBA woodWall = new ColorRGBA(0.5f, 0.35f, 0.2f, 1f);
                ColorRGBA beam = new ColorRGBA(0.3f, 0.15f, 0.05f, 1f);
                ColorRGBA roof = new ColorRGBA(0.6f, 0.2f, 0.15f, 1f);

                float w = (float) (wWall * 1.2);
                float h = (float) (hWall * 0.9);

                b.rectGrad(-w * 0.5f, 0, w, h, darker(woodWall), woodWall);

                b.line(-w * 0.5f, 0, -w * 0.5f, h, 0.08f, beam);
                b.line(w * 0.5f, 0, w * 0.5f, h, 0.08f, beam);
                b.line(-w * 0.5f, h, w * 0.5f, h, 0.08f, beam);

                b.tri(-w * 0.55f, h, w * 0.55f, h, 0, h + z * 6, roof);
                b.tri(-w * 0.55f, h, w * 0.55f, h, 0, h + z * 2, darker(roof));

                b.rect(-w * 0.15f, 0, w * 0.3f, h * 0.45f, beam);
                b.tri(-w * 0.25f, h * 0.45f, w * 0.25f, h * 0.45f, 0, h * 0.7f, darker(roof));

                hutWindow(b, -w * 0.4f, h * 0.2f, 0.2, 0.25);
                hutWindow(b, w * 0.2f, h * 0.2f, 0.2, 0.25);

                ColorRGBA barrel = new ColorRGBA(0.4f, 0.25f, 0.15f, 1f);
                b.ellipse(-w * 0.35f, 0.15f, 0.12f, 0.18f, barrel);
                b.ellipse(-w * 0.25f, 0.1f, 0.1f, 0.15f, darker(barrel));

                b.line(w * 0.4f, h * 0.5f, w * 0.55f, h * 0.5f, 0.03f, beam);
                b.rect(w * 0.45f, h * 0.35f, 0.15f, 0.15f, beam);
                b.ellipse(w * 0.525f, h * 0.425f, 0.05f, 0.05f, new ColorRGBA(1f, 0.8f, 0.2f, 1f));

                b.rect(w * 0.15f, h * 0.8f, 0.18f, 0.4f, darker(new ColorRGBA(0.5f, 0.5f, 0.55f, 1f)));
                smoke(b, w * 0.24f, h * 1.25f, frame);
            }
            case MARKET -> {
                ColorRGBA wood = new ColorRGBA(0.4f, 0.25f, 0.15f, 1f);
                ColorRGBA shadowWood = darker(wood);
                ColorRGBA awning1 = new ColorRGBA(0.8f, 0.2f, 0.2f, 1f);
                ColorRGBA awning2 = new ColorRGBA(0.2f, 0.4f, 0.8f, 1f);
                ColorRGBA awning3 = new ColorRGBA(0.9f, 0.7f, 0.1f, 1f);

                double stW = wWall * 0.4;
                double stH = hWall * 0.7;

                b.rect(-stW * 0.5, stH * 0.2, stW, stH * 0.4, shadowWood);
                b.line(-stW * 0.45, stH * 0.2, -stW * 0.45, stH * 1.3, 0.04, shadowWood);
                b.line(stW * 0.45, stH * 0.2, stW * 0.45, stH * 1.3, 0.04, shadowWood);
                b.tri(-stW * 0.65, stH * 1.2, stW * 0.65, stH * 1.2, 0, stH * 1.6, awning3);

                b.rect(-stW * 0.3, stH * 0.05, 0.15, 0.15, new ColorRGBA(0.5f, 0.4f, 0.3f, 1f));

                b.rect(-wWall * 0.45, 0, stW, stH * 0.4, wood);
                b.line(-wWall * 0.4, 0, -wWall * 0.4, stH, 0.04, wood);
                b.line(-wWall * 0.1, 0, -wWall * 0.1, stH, 0.04, wood);
                b.tri(-wWall * 0.55, stH, -wWall * 0.0, stH, -wWall * 0.25, stH + 0.3, awning1);

                b.ellipse(-wWall * 0.35, stH * 0.45, 0.05, 0.05, new ColorRGBA(1f, 0.3f, 0.3f, 1f));
                b.ellipse(-wWall * 0.25, stH * 0.45, 0.06, 0.05, new ColorRGBA(0.4f, 0.8f, 0.2f, 1f));
                b.ellipse(-wWall * 0.30, stH * 0.48, 0.04, 0.04, new ColorRGBA(1f, 0.8f, 0.1f, 1f));

                b.rect(wWall * 0.05, 0, stW, stH * 0.4, wood);
                b.line(wWall * 0.1, 0, wWall * 0.1, stH, 0.04, wood);
                b.line(wWall * 0.4, 0, wWall * 0.4, stH, 0.04, wood);
                b.tri(wWall * 0.0, stH, wWall * 0.55, stH, wWall * 0.25, stH + 0.3, awning2);

                b.rect(wWall * 0.15, stH * 0.42, 0.15, 0.03, new ColorRGBA(0.7f, 0.7f, 0.75f, 1f));
                b.rect(wWall * 0.25, stH * 0.46, 0.12, 0.03, new ColorRGBA(0.6f, 0.6f, 0.65f, 1f));
            }
            default -> {
                ColorRGBA wall = hsb((int) (30 + 30 * rnd(seed, 4)), 0.45f, 0.72f);
                ColorRGBA beam = new ColorRGBA(0.35f, 0.22f, 0.12f, 1f);
                ColorRGBA roof = hsb((int) (8 + 28 * rnd(seed, 5)), 0.80f, 0.50f);
                ColorRGBA roofLit = lerp(roof, new ColorRGBA(1.0f, 0.92f, 0.75f, 1f), 0.25f);
                ColorRGBA stone = new ColorRGBA(0.48f, 0.48f, 0.55f, 1f);
                double base = hWall * 0.15;

                b.rectGrad(-wWall / 2, 0, wWall, base, darker(stone), stone);
                b.rectGrad(-wWall / 2, base, wWall, hWall - base, darker(wall), wall);

                b.line(-wWall / 2, base, -wWall / 2, hWall, 0.06, beam);
                b.line(wWall / 2, base, wWall / 2, hWall, 0.06, beam);
                b.line(-wWall / 2, hWall, wWall / 2, hWall, 0.06, beam);
                b.line(-wWall / 2, base, wWall / 2, base, 0.06, beam);

                if (rnd(seed, 8) < 0.7) {
                    boolean toRight = rnd(seed, 9) < 0.5;
                    b.line(toRight ? -wWall / 2 : wWall / 2, base, 0, hWall, 0.05, beam);
                    if (wWall > 2.0) {
                        b.line(toRight ? wWall / 2 : -wWall / 2, base, 0, hWall, 0.05, beam);
                    }
                }

                boolean doorLeft = rnd(seed, 7) < 0.5;
                double dw = wWall * 0.25, dh = (hWall - base) * 0.65;
                double doorX = doorLeft ? -wWall * 0.35 : wWall * 0.10;

                b.rect(doorX - 0.04, base, dw + 0.08, dh + 0.04, beam);
                b.rectGrad(doorX, base, dw, dh, darker(beam), new ColorRGBA(0.46f, 0.31f, 0.16f, 1f));

                b.line(doorX + dw * 0.33, base, doorX + dw * 0.33, base + dh, 0.015, darker(darker(beam)));
                b.line(doorX + dw * 0.66, base, doorX + dw * 0.66, base + dh, 0.015, darker(darker(beam)));

                b.ellipse(doorX + dw * (doorLeft ? 0.8 : 0.2), base + dh * 0.5, 0.03, 0.04, new ColorRGBA(0.7f, 0.7f, 0.7f, 1f));
                b.ellipse(doorX + dw * (doorLeft ? 0.8 : 0.2), base + dh * 0.5, 0.02, 0.02, new ColorRGBA(0.85f, 0.7f, 0.25f, 1f));

                double ww = wWall * 0.22, wh = (hWall - base) * 0.35;
                double winY = base + (hWall - base) * 0.40;
                double winX = doorLeft ? wWall * 0.15 : -wWall * 0.35;
                hutWindow(b, winX, winY, ww, wh);
                if (wWall > 2.2) {
                    hutWindow(b, doorLeft ? wWall * 0.15 - ww - 0.15 : -wWall * 0.35 + ww + 0.15, winY, ww, wh);
                }

                double peak = hWall + z * (6 + 4 * rnd(seed, 6));

                b.tri(-wWall / 2, hWall - 0.1, 0, hWall + 0.2, wWall / 2, hWall - 0.1, darker(darker(wall)));

                b.tri(-wWall / 2 - 0.35, hWall, 0, peak, 0.02, hWall, darker(roof));
                b.tri(-0.02, hWall, 0, peak, wWall / 2 + 0.35, hWall, roofLit);
                b.line(-wWall / 2 - 0.35, hWall, wWall / 2 + 0.35, hWall, 0.08, darker(darker(roof)));

                double chX = wWall * 0.22;
                double slope = chX / (wWall / 2 + 0.35);
                double chBaseY = peak + (hWall - peak) * slope;

                b.rectGrad(chX - 0.08, chBaseY - 0.1, 0.16, 0.4, darker(stone), stone);
                b.rect(chX - 0.1, chBaseY + 0.3, 0.2, 0.06, darker(stone));
                smoke(b, chX, chBaseY + 0.4, frame);
            }
        }
        return b.build();
    }

    // Skaly: cieniowane metaballe + krawedzie, mech, gruz; zloto jako zyla z blaskiem
    private Shape buildMineral(ResourceNode.Type type, long s) {
        B b = new B();
        switch (type) {
            case STONE -> {
                ColorRGBA g1 = new ColorRGBA(0.7f, 0.7f, 0.75f, 1f);
                ColorRGBA g2 = new ColorRGBA(0.5f, 0.5f, 0.55f, 1f);
                ColorRGBA lit = new ColorRGBA(0.85f, 0.85f, 0.90f, 1f);
                ColorRGBA moss = new ColorRGBA(0.32f, 0.48f, 0.26f, 1f);
                b.ellipse(0, 0.06, 0.75, 0.14, new ColorRGBA(0f, 0f, 0f, 0.16f));   // cien u podstawy
                // gruz u stop glazow
                b.ellipse(-0.55, 0.10, 0.10, 0.06, g2);
                b.ellipse(0.58, 0.08, 0.08, 0.05, darker(g2));
                b.ellipse(0.30, 0.06, 0.06, 0.04, g2);
                int clusters = 5 + (int) (rnd(s, 3) * 4);
                for (int i = 0; i < clusters; i++) {
                    double px = (rnd(s, 10 + i) - 0.5) * 1.0;
                    double py = (rnd(s, 20 + i) - 0.5) * 0.5 + 0.3;
                    double pr = 0.3 + 0.2 * rnd(s, 30 + i);
                    ColorRGBA base = i % 2 == 0 ? g1 : g2;
                    b.ellipseGrad(px, py, pr, pr * 0.8, darker(base), base);        // bryla cieniowana
                    b.ellipse(px - pr * 0.3, py + pr * 0.35, pr * 0.35, pr * 0.22, lit);   // swiatlo gora-lewo
                    if (rnd(s, 40 + i) < 0.5) {                                     // krawedz/pekniecie
                        b.line(px - pr * 0.4, py + pr * 0.1, px + pr * 0.35, py - pr * 0.25,
                                0.025, darker(g2));
                    }
                }
                // mech od polnocnej (prawej-dolnej) strony najwiekszych glazow
                b.ellipse(0.18, 0.16, 0.20, 0.09, moss);
                b.ellipse(-0.30, 0.12, 0.14, 0.07, darker(moss));
            }
            case GOLD -> {
                ColorRGBA rock = new ColorRGBA(0.5f, 0.45f, 0.4f, 1f);
                ColorRGBA rockLt = new ColorRGBA(0.65f, 0.60f, 0.54f, 1f);
                ColorRGBA gold = new ColorRGBA(1.0f, 0.85f, 0.2f, 1f);
                ColorRGBA goldHi = new ColorRGBA(1.0f, 0.97f, 0.75f, 1f);
                b.ellipse(0, 0.06, 0.72, 0.13, new ColorRGBA(0f, 0f, 0f, 0.16f));   // cien
                b.ellipse(-0.52, 0.09, 0.09, 0.05, darker(rock));                    // gruz
                b.ellipse(0.50, 0.07, 0.07, 0.045, rock);
                int clusters = 5 + (int) (rnd(s, 3) * 3);
                for (int i = 0; i < clusters; i++) {
                    double px = (rnd(s, 10 + i) - 0.5) * 1.0;
                    double py = (rnd(s, 20 + i) - 0.5) * 0.5 + 0.3;
                    double pr = 0.3 + 0.2 * rnd(s, 30 + i);
                    b.ellipseGrad(px, py, pr, pr * 0.8, darker(rock), rock);
                    b.ellipse(px - pr * 0.3, py + pr * 0.35, pr * 0.32, pr * 0.20, rockLt);
                }
                // ZYLA ZLOTA: laman linia biegnaca przez skale + bryłki wzdluz niej
                double vx = -0.42, vy = 0.18;
                for (int i = 0; i < 4; i++) {
                    double nx = vx + 0.22 + rnd(s, 50 + i) * 0.08;
                    double ny = vy + (rnd(s, 55 + i) - 0.35) * 0.22 + 0.08;
                    b.line(vx, vy, nx, ny, 0.045, gold);
                    b.line(vx, vy, nx, ny, 0.02, goldHi);                            // jasny rdzen zyly
                    vx = nx;
                    vy = ny;
                }
                for (int i = 0; i < 3; i++) {                                        // brylki przy zyle
                    double px = -0.30 + rnd(s, 60 + i) * 0.6;
                    double py = 0.18 + rnd(s, 65 + i) * 0.25;
                    double pr = 0.07 + 0.07 * rnd(s, 70 + i);
                    b.ellipseGrad(px, py, pr, pr, darker(gold), gold);
                    b.ellipse(px - pr * 0.3, py + pr * 0.3, pr * 0.35, pr * 0.35, goldHi);   // blik
                }
                // iskra przyciagajaca oko (krzyzyk blasku na najwiekszej brylce)
                b.line(-0.08, 0.44, 0.02, 0.44, 0.018, goldHi);
                b.line(-0.03, 0.39, -0.03, 0.49, 0.018, goldHi);
            }
            case SAND -> {
                ColorRGBA sand = new ColorRGBA(0.95f, 0.85f, 0.5f, 1f);
                ColorRGBA sandDk = new ColorRGBA(0.80f, 0.68f, 0.38f, 1f);
                ColorRGBA sandLt = new ColorRGBA(1.0f, 0.94f, 0.68f, 1f);
                b.ellipse(0, 0.05, 0.75, 0.10, new ColorRGBA(0f, 0f, 0f, 0.12f));   // cien
                // dwie wydmy: cieniowany nawis + rozswietlony grzbiet (swiatlo gora-lewo)
                b.arcGrad(0.12, 0.05, 0.70, 0.40, 0, Math.PI, sandDk, sand);
                b.arcGrad(-0.28, 0.05, 0.45, 0.28, 0, Math.PI, sandDk, sandLt);
                b.line(-0.62, 0.22, -0.02, 0.32, 0.03, sandLt);                      // grzbiet mniejszej
                b.line(-0.10, 0.40, 0.55, 0.28, 0.03, sandLt);                       // grzbiet wiekszej
                // zmarszczki wiatru: krotkie lukowate kreski zamiast prostych linii
                for (int i = 0; i < 4; i++) {
                    double rx = -0.35 + rnd(s, 80 + i) * 0.7;
                    double ry = 0.10 + rnd(s, 85 + i) * 0.16;
                    b.arc(rx, ry, 0.10 + rnd(s, 88 + i) * 0.06, 0.035, Math.PI * 0.15, Math.PI * 0.85, sandDk);
                }
                // kepka suchej trawy + muszelka (pustynny sztafaz)
                ColorRGBA dry = new ColorRGBA(0.72f, 0.62f, 0.30f, 1f);
                b.line(0.42, 0.12, 0.38, 0.34, 0.02, dry);
                b.line(0.45, 0.12, 0.49, 0.32, 0.02, dry);
                b.line(0.44, 0.12, 0.43, 0.38, 0.02, darker(dry));
                b.ellipse(-0.48, 0.10, 0.045, 0.035, new ColorRGBA(0.95f, 0.92f, 0.85f, 1f));   // muszelka
                b.arc(-0.48, 0.10, 0.045, 0.035, 0, Math.PI, new ColorRGBA(0.82f, 0.76f, 0.66f, 1f));
            }
        }
        return b.build();
    }

    private Shape buildCrop(int growthBucket, boolean mature, int frame) {
        B b = new B();
        double g = growthBucket / 5.0;
        double z = 0.12;
        double hgt = z * (1.5 + 5 * g);
        long s = 7331L;                                    // staly wariant: kafle zagonu spojne ze soba
        double sway = frame == 1 ? 0.06 : (frame == 2 ? -0.06 : 0);

        ColorRGBA soil = new ColorRGBA(0.30f, 0.21f, 0.13f, 1f);
        ColorRGBA soilLt = new ColorRGBA(0.45f, 0.33f, 0.20f, 1f);
        ColorRGBA stalk = mature ? new ColorRGBA(0.80f, 0.68f, 0.26f, 1f)
                : new ColorRGBA(0.34f, 0.66f, 0.20f, 1f);
        ColorRGBA stalkLt = mature ? new ColorRGBA(0.95f, 0.85f, 0.40f, 1f)
                : new ColorRGBA(0.50f, 0.84f, 0.30f, 1f);
        ColorRGBA ear = new ColorRGBA(1.0f, 0.84f, 0.22f, 1f);
        ColorRGBA earLt = new ColorRGBA(1.0f, 0.96f, 0.60f, 1f);

        // ZAGON: spulchniona redlina - kafel czyta sie jako uprawa, nie kepa trawy
        b.ellipseGrad(0, z * 0.30, z * 2.5, z * 0.5, soil, soilLt);
        b.ellipse(-z * 1.3, z * 0.26, z * 0.55, z * 0.15, soil);
        b.ellipse(z * 1.2, z * 0.24, z * 0.5, z * 0.13, soil);

        int n = 4;
        for (int i = 0; i < n; i++) {
            double ox = (i - (n - 1) / 2.0) * z * 1.25 + (rnd(s, 10 + i) - 0.5) * z * 0.4;
            double h = hgt * (0.78 + 0.42 * rnd(s, 20 + i));      // kazde zdzblo innej wysokosci
            double base = z * 0.32;
            double tipX = ox + sway * h * 2.2;                    // wierzcholek klania sie na wietrze
            double tipY = base + h;
            b.line(ox, base, tipX, tipY, z * 0.17, darker(stalk));         // zdzblo
            b.line(ox, base + h * 0.15, tipX, tipY, z * 0.08, stalkLt);    // jasny grzbiet od slonca
            double side = (i % 2 == 0) ? 1 : -1;                            // listek na przemian
            b.ellipseRot(ox + (tipX - ox) * 0.5 + side * z * 0.3, base + h * 0.5,
                    z * 0.36, z * 0.075, side * 0.45, stalk);

            if (mature) {                                          // KLOS: ziarna w dwoch rzedach + osci
                for (int k = 0; k < 3; k++) {
                    double ky = tipY + k * z * 0.20;
                    double kx = tipX + sway * z * 0.25 * k;
                    b.ellipseGrad(kx - z * 0.10, ky, z * 0.11, z * 0.10, darker(ear), ear);
                    b.ellipseGrad(kx + z * 0.10, ky + z * 0.07, z * 0.11, z * 0.10, darker(ear), ear);
                }
                double topY = tipY + z * 0.72;
                b.ellipseGrad(tipX, topY, z * 0.10, z * 0.13, darker(ear), earLt);
                b.line(tipX, topY, tipX - z * 0.26, topY + z * 0.5, z * 0.022, earLt);
                b.line(tipX, topY, tipX + z * 0.20, topY + z * 0.55, z * 0.022, earLt);
            } else if (g > 0.45) {
                b.ellipseGrad(tipX, tipY + z * 0.12, z * 0.075, z * 0.16,
                        darker(stalk), stalkLt);                   // zawiazek klosa
            }
        }
        return b.build();
    }

    private Shape buildPalisade(int level, long s) {
        B b = new B();
        ColorRGBA wood = new ColorRGBA(0.42f, 0.30f, 0.17f, 1f);
        ColorRGBA woodLt = new ColorRGBA(0.55f, 0.41f, 0.25f, 1f);
        ColorRGBA woodDk = darker(wood);
        // cien u podstawy - segment osadzony w gruncie
        b.ellipse(0, 0.04, 0.55, 0.09, new ColorRGBA(0f, 0f, 0f, 0.15f));
        int poles = level <= 2 ? 3 : 4;                      // gestosc rosnie z poziomem
        double h = 0.55 + 0.10 * level;                      // wysokosc: 0.65 (lv1) .. 1.05 (lv5)
        for (int i = 0; i < poles; i++) {
            double px = -0.42 + i * (0.84 / (poles - 1)) + (rnd(s, 10 + i) - 0.5) * 0.06;
            double ph = h * (0.88 + 0.24 * rnd(s, 20 + i));  // kazdy pal inny
            ColorRGBA base = rnd(s, 30 + i) < 0.5 ? wood : woodLt;
            b.rectGrad(px - 0.055, 0, 0.11, ph, woodDk, base);          // pal
            if (level >= 3) {
                b.tri(px - 0.055, ph, px + 0.055, ph, px, ph + 0.14, base);   // zaostrzenie
            }
            b.ellipse(px - 0.02, ph * 0.7, 0.025, ph * 0.22, woodLt);   // rozswietlenie gora-lewo
        }
        if (level >= 3) {                                     // poprzeczka spina ostrokol
            b.line(-0.46, h * 0.55, 0.46, h * 0.58, 0.05, woodDk);
        }
        if (level >= 5) {                                     // druga poprzeczka: mur pelny
            b.line(-0.46, h * 0.25, 0.46, h * 0.28, 0.05, woodDk);
        }
        return b.build();
    }

    // =====================================================================
    // BUILDER B (GŁADKIE WEKTORY Z ROZDZIELCZOŚCIĄ 32 SEGMENTÓW)
    // =====================================================================
    private static final class B {

        private final List<Float> xyz = new ArrayList<>();
        private final List<Float> rgba = new ArrayList<>();
        private final List<Integer> idx = new ArrayList<>();
        private int n = 0;
        private double layer = 0;
        private double rotCos = 1, rotSin = 0;

        private void nextLayer() {
            layer += LAYER_Z;
        }

        private int vtx(double x, double y, ColorRGBA c) {
            double rx = x * rotCos - y * rotSin;
            double ry = x * rotSin + y * rotCos;
            xyz.add((float) rx);
            xyz.add((float) ry);
            xyz.add((float) layer);
            rgba.add(c.r);
            rgba.add(c.g);
            rgba.add(c.b);
            rgba.add(c.a);
            return n++;
        }

        void tri(double ax, double ay, double bx, double by, double cx, double cy, ColorRGBA c) {
            nextLayer();
            int i = vtx(ax, ay, c), j = vtx(bx, by, c), k = vtx(cx, cy, c);
            idx.add(i);
            idx.add(j);
            idx.add(k);
        }

        void rect(double x, double y, double w, double h, ColorRGBA c) {
            rectGrad(x, y, w, h, c, c);
        }

        void rectGrad(double x, double y, double w, double h, ColorRGBA cBottom, ColorRGBA cTop) {
            nextLayer();
            int a = vtx(x, y, cBottom), bb = vtx(x + w, y, cBottom);
            int cc = vtx(x + w, y + h, cTop), dd = vtx(x, y + h, cTop);
            idx.add(a);
            idx.add(bb);
            idx.add(cc);
            idx.add(a);
            idx.add(cc);
            idx.add(dd);
        }

        void ellipse(double cx, double cy, double rx, double ry, ColorRGBA c) {
            ellipseGrad(cx, cy, rx, ry, c, c);
        }

        void ellipseGrad(double cx, double cy, double rx, double ry, ColorRGBA cEdge, ColorRGBA cCenter) {
            arcGrad(cx, cy, rx, ry, 0, Math.PI * 2, cEdge, cCenter);
        }

        /**
         * Elipsa obrocona o kat angle (radiany) wokol wlasnego srodka.
         */
        void ellipseRot(double cx, double cy, double rx, double ry, double angle, ColorRGBA c) {
            nextLayer();
            double ca = Math.cos(angle), sa = Math.sin(angle);
            int center = vtx(cx, cy, c);
            int prev = -1;
            for (int i = 0; i <= ELLIPSE_SEG; i++) {
                double a = Math.PI * 2 * (i / (double) ELLIPSE_SEG);
                double ex = Math.cos(a) * rx, ey = Math.sin(a) * ry;
                int v = vtx(cx + ex * ca - ey * sa, cy + ex * sa + ey * ca, c);
                if (prev >= 0) {
                    idx.add(center);
                    idx.add(prev);
                    idx.add(v);
                }
                prev = v;
            }
        }

        void arc(double cx, double cy, double rx, double ry, double a0, double a1, ColorRGBA c) {
            arcGrad(cx, cy, rx, ry, a0, a1, c, c);
        }

        void arcGrad(double cx, double cy, double rx, double ry, double a0, double a1, ColorRGBA cEdge, ColorRGBA cCenter) {
            nextLayer();
            int center = vtx(cx, cy, cCenter);
            int prev = -1;
            for (int i = 0; i <= ELLIPSE_SEG; i++) {
                double a = a0 + (a1 - a0) * (i / (double) ELLIPSE_SEG);
                int v = vtx(cx + Math.cos(a) * rx, cy + Math.sin(a) * ry, cEdge);
                if (prev >= 0) {
                    idx.add(center);
                    idx.add(prev);
                    idx.add(v);
                }
                prev = v;
            }
        }

        void line(double x0, double y0, double x1, double y1, double width, ColorRGBA c) {
            nextLayer();
            double dx = x1 - x0, dy = y1 - y0;
            double len = Math.hypot(dx, dy);
            if (len < 1e-6) {
                return;
            }
            double nx = -dy / len * width * 0.5, ny = dx / len * width * 0.5;
            int a = vtx(x0 + nx, y0 + ny, c), bb = vtx(x1 + nx, y1 + ny, c);
            int cc = vtx(x1 - nx, y1 - ny, c), dd = vtx(x0 - nx, y0 - ny, c);
            idx.add(a);
            idx.add(bb);
            idx.add(cc);
            idx.add(a);
            idx.add(cc);
            idx.add(dd);
        }

        Shape build() {
            float[] p = new float[xyz.size()];
            for (int i = 0; i < p.length; i++) {
                p[i] = xyz.get(i);
            }
            float[] c = new float[rgba.size()];
            for (int i = 0; i < c.length; i++) {
                c[i] = rgba.get(i);
            }
            int[] ix = new int[idx.size()];
            for (int i = 0; i < ix.length; i++) {
                ix[i] = idx.get(i);
            }
            return new Shape(p, c, ix, n);
        }

        void setRotation(double angle) {
            rotCos = Math.cos(angle);
            rotSin = Math.sin(angle);
        }

    }

    // ---------- pomocnicze ----------
    private static int bucket(long seed, int n) {
        return (int) (rnd(seed, 99) * n);
    }

    private static long vseed(int variant) {
        return (variant + 1L) * 0x9E3779B97F4A7C15L;
    }

    private static ColorRGBA hsb(int hueDeg, float sat, float bri) {
        Color c = Color.getHSBColor((((hueDeg % 360) + 360) % 360) / 360f, clamp01(sat), clamp01(bri));
        return new ColorRGBA(c.getRed() / 255f, c.getGreen() / 255f, c.getBlue() / 255f, 1f);
    }

    private static ColorRGBA darker(ColorRGBA c) {
        return new ColorRGBA(c.r * 0.7f, c.g * 0.7f, c.b * 0.7f, c.a);
    }

    private static ColorRGBA lerp(ColorRGBA a, ColorRGBA b, float t) {
        return new ColorRGBA(a.r + (b.r - a.r) * t, a.g + (b.g - a.g) * t, a.b + (b.b - a.b) * t, 1f);
    }

    private static ColorRGBA tint(ColorRGBA base, long s) {
        float f = 0.9f + 0.4f * (float) rnd(s, 50); // Zwiększony mnożnik dla bardziej wyrazistych zwierząt
        return new ColorRGBA(clamp01(base.r * f), clamp01(base.g * f), clamp01(base.b * f), 1f);
    }

    private static float clamp01(float v) {
        return v < 0 ? 0 : (v > 1 ? 1 : v);
    }

    private static double rnd(long seed, int salt) {
        long h = seed + salt * 0x9E3779B97F4A7C15L;
        h ^= (h >>> 30);
        h *= 0xBF58476D1CE4E5B9L;
        h ^= (h >>> 27);
        h *= 0x94D049BB133111EBL;
        h ^= (h >>> 31);
        return ((h >>> 11) & 0x1FFFFFFFFFFFFFL) / (double) (1L << 53);
    }

    public Shape grave(long seed) {
        int v = bucket(seed, 8);
        return cache.computeIfAbsent("grave_" + v, k -> buildGrave(vseed(v)));
    }

    private Shape buildGrave(long s) {
        B b = new B();
        double u = 0.34;
        ColorRGBA stone = new ColorRGBA(0.56f, 0.55f, 0.53f, 1f);
        ColorRGBA stoneLt = new ColorRGBA(0.72f, 0.71f, 0.68f, 1f);
        ColorRGBA earth = new ColorRGBA(0.32f, 0.24f, 0.16f, 1f);
        ColorRGBA moss = new ColorRGBA(0.30f, 0.45f, 0.24f, 1f);
        double tilt = (rnd(s, 3) - 0.5) * 0.22;                  // kazda plyta przechylona inaczej

        b.ellipse(0, 0.05 * u, 0.95 * u, 0.16 * u, new ColorRGBA(0f, 0f, 0f, 0.14f));   // cien
        b.ellipseGrad(0, 0.12 * u, 0.80 * u, 0.22 * u, darker(earth), earth);           // kopczyk ziemi
        b.ellipse(-0.30 * u, 0.16 * u, 0.22 * u, 0.07 * u, moss);                       // darn
        // plyta: zaokraglona gora, cieniowana, lekko przechylona
        b.ellipseRot(0.02 * u + tilt * 0.5, 0.72 * u, 0.30 * u, 0.34 * u, tilt, stone);
        b.rectGrad(-0.28 * u + tilt, 0.14 * u, 0.56 * u, 0.60 * u, darker(stone), stone);
        b.line(-0.20 * u + tilt, 0.24 * u, -0.20 * u + tilt, 0.78 * u, 0.06 * u, stoneLt);  // swiatlo gora-lewo
        b.line(-0.12 * u + tilt, 0.52 * u, 0.12 * u + tilt, 0.52 * u, 0.05 * u, darker(stone));  // ryty znak
        b.line(0 + tilt, 0.40 * u, 0 + tilt, 0.66 * u, 0.05 * u, darker(stone));
        return b.build();
    }

    public Shape soul(int frame) {
        return cache.computeIfAbsent("soul_" + frame, k -> buildSoul(frame));
    }

    private Shape buildSoul(int frame) {
        B b = new B();
        double u = 0.45;
        // UWAGA: material sprite'ow NIE miesza alfy (bucket Opaque) - poswiata rysowana
        // tutaj wychodzila pelnym bialym kolem zaslaniajacym postac. Poswiate robi renderer
        // (addGlowDisc, bucket Transparent); sprite ma dawac wylacznie czytelna sylwetke.
        ColorRGBA edge = new ColorRGBA(0.38f, 0.45f, 0.70f, 1f);   // chlodny obrys - bez niego biel ginie na niebie
        ColorRGBA robeSh = new ColorRGBA(0.70f, 0.77f, 0.94f, 1f);
        ColorRGBA robe = new ColorRGBA(0.94f, 0.96f, 1.00f, 1f);
        ColorRGBA lit = new ColorRGBA(1f, 1f, 1f, 1f);
        ColorRGBA wingSh = new ColorRGBA(0.62f, 0.71f, 0.90f, 1f);
        ColorRGBA wing = new ColorRGBA(0.98f, 0.99f, 1.00f, 1f);
        ColorRGBA skin = new ColorRGBA(1.00f, 0.94f, 0.84f, 1f);
        ColorRGBA gold = new ColorRGBA(1.00f, 0.82f, 0.24f, 1f);
        ColorRGBA goldLit = new ColorRGBA(1.00f, 0.98f, 0.70f, 1f);

        double flap = frame == 0 ? 0.55 : (frame == 1 ? 0.15 : -0.30);
        double bob = -flap * 0.07 * u;      // zamach w dol unosi dusze - ruch czyta sie jako lot

        // --- SKRZYDLA (za postacia): obrys, pioro glowne, lotki, blask u nasady ---
        for (int sgn = -1; sgn <= 1; sgn += 2) {
            double sx = sgn * 0.12 * u, sy = 0.70 * u + bob;
            double tx = sgn * 0.98 * u, ty = (0.70 + flap * 0.62) * u + bob;
            double mx = (sx + tx) * 0.5, my = (sy + ty) * 0.5;
            double len = Math.hypot(tx - sx, ty - sy) * 0.5;
            double ang = Math.atan2(ty - sy, tx - sx);
            b.ellipseRot(mx, my, len * 1.12, 0.27 * u, ang, edge);                 // obrys
            b.ellipseRot(mx, my, len, 0.21 * u, ang, wing);                        // pioro glowne
            b.ellipseRot(mx + Math.cos(ang) * len * 0.22, my + Math.sin(ang) * len * 0.22 - 0.09 * u,
                    len * 0.62, 0.11 * u, ang - sgn * 0.14, wingSh);               // lotki w cieniu
            b.ellipseRot(mx - Math.cos(ang) * len * 0.34, my - Math.sin(ang) * len * 0.34 + 0.04 * u,
                    len * 0.40, 0.09 * u, ang + sgn * 0.10, lit);                  // swiatlo u nasady
        }

        // --- SZATKA: kroplowy ksztalt z ciemnym obrysem i wyraznym cieniowaniem ---
        b.tri(-0.35 * u, 0.66 * u + bob, 0.35 * u, 0.66 * u + bob, 0, -0.24 * u + bob, edge);
        b.ellipse(0, 0.62 * u + bob, 0.36 * u, 0.41 * u, edge);
        b.tri(-0.27 * u, 0.62 * u + bob, 0.27 * u, 0.62 * u + bob, 0, -0.14 * u + bob, robeSh);
        b.ellipseGrad(0, 0.60 * u + bob, 0.28 * u, 0.34 * u, robeSh, robe);
        b.ellipse(-0.10 * u, 0.70 * u + bob, 0.10 * u, 0.17 * u, lit);             // swiatlo gora-lewo
        b.line(0.07 * u, 0.56 * u + bob, 0.02 * u, 0.00 * u + bob, 0.035 * u, robeSh);   // faldy szaty
        b.line(-0.11 * u, 0.48 * u + bob, -0.04 * u, 0.04 * u + bob, 0.028 * u, robeSh);

        // --- GLOWKA ---
        b.ellipse(0, 1.02 * u + bob, 0.25 * u, 0.25 * u, edge);
        b.ellipseGrad(0, 1.02 * u + bob, 0.20 * u, 0.20 * u, robeSh, skin);
        b.ellipse(-0.06 * u, 1.09 * u + bob, 0.07 * u, 0.06 * u, lit);

        // --- AUREOLA: PIERSCIEN z odcinkow (srodek zostaje pusty - pelna elipsa dawala
        //     zloty placek na twarzy, bo alfa nie dziala) ---
        double hy = 1.34 * u + bob, hrx = 0.27 * u, hry = 0.095 * u;
        int seg = 12;
        for (int i = 0; i < seg; i++) {
            double a0 = i / (double) seg * Math.PI * 2, a1 = (i + 1) / (double) seg * Math.PI * 2;
            ColorRGBA c = Math.sin(a0) > 0 ? goldLit : gold;                       // gorny luk jasniejszy
            b.line(Math.cos(a0) * hrx, hy + Math.sin(a0) * hry,
                    Math.cos(a1) * hrx, hy + Math.sin(a1) * hry, 0.055 * u, c);
        }

        // --- ISKRY WNIEBOWSTAPIENIA: drobiny odrywajace sie od szaty (ruch ku gorze) ---
        for (int i = 0; i < 3; i++) {
            double sx = (-0.28 + i * 0.26) * u;
            double sy = (-0.22 - i * 0.14 + flap * 0.18) * u + bob;
            b.ellipse(sx, sy, 0.045 * u, 0.062 * u, i == 1 ? goldLit : lit);
        }
        return b.build();
    }

}
