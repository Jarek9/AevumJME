package pl.aevum.sim;

import java.io.Serializable;

/**
 * Globalne wydarzenia atmosferyczne/magiczne, które wpływają na całą mapę.
 * Odseparowane od renderera, by można je było zapisywać/logować w kronice.
 */
public class GlobalEvent implements Serializable {
    private static final long serialVersionUID = 1L;

    public enum Type {
        CLEAR_SKY("event.clear_sky"),
        BLOOD_MOON("event.bloodmoon"),
        SOLAR_ECLIPSE("event.eclipse"),
        AURORA_BOREALIS("event.aurora");

        public final String key;
        Type(String key) { this.key = key; }
    }

    private Type currentEvent = Type.CLEAR_SKY;
    private double duration;       // Ile sekund zostało do końca wydarzenia
    private double cooldown;       // Ile sekund musi minąć przed kolejnym losowym wydarzeniem

    public GlobalEvent() {
        this.cooldown = 120.0; // Startowe 2 minuty spokoju
    }

    /**
     * Aktualizuje stan wydarzeń. Wywoływane w pętli symulacji.
     * @param dt Delta czasu
     * @param isNight Czy jest noc (krwawy księżyc wymaga nocy)
     * @return Zwraca true, jeśli wydarzenie właśnie się zmieniło (przydatne do dźwięków/UI)
     */
    public boolean update(float dt, boolean isNight) {
        if (currentEvent != Type.CLEAR_SKY) {
            duration -= dt;
            if (duration <= 0) {
                currentEvent = Type.CLEAR_SKY;
                cooldown = 150 + Math.random() * 200; // Przerwa po evencie
                return true; // Zmiana stanu
            }
            return false;
        }

        cooldown -= dt;
        if (cooldown <= 0) {
            // Losowanie nowego wydarzenia (tylko specyficzne warunki)
            double roll = Math.random();
            
            if (isNight && roll < 0.12) {
                currentEvent = Type.BLOOD_MOON;
                duration = 30 + (int)(Math.random() * 20); // 30-50 sekund
                return true;
            } else if (!isNight && roll < 0.15) {
                currentEvent = Type.SOLAR_ECLIPSE;
                duration = 15 + (int)(Math.random() * 10); // Rzadkie, krótkie
                return true;
            }
            
            // Jeśli nie wylosowano, ustaw krótki cooldown by nie losować co klatkę
            cooldown = 10.0; 
        }
        return false;
    }

    public Type getCurrentEvent() {
        return currentEvent;
    }

    public double getDuration() {
        return Math.max(0, duration);
    }

    // Metody helper dla renderera (zastępują bezpośrednie sprawdzanie booleanów w RenderAppState)
    public boolean isBloodMoon() { return currentEvent == Type.BLOOD_MOON; }
    public boolean isEclipse() { return currentEvent == Type.SOLAR_ECLIPSE; }
    
    /**
     * Wymuszenie wydarzenia (np. przez moc Boga lub skrypt).
     */
    public void forceEvent(Type type, double durationSec) {
        this.currentEvent = type;
        this.duration = durationSec;
    }
}