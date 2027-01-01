package pl.aevum.sim;

import pl.aevum.npc.Npc;

/**
 * Pojedyncze zlecenie generowane przez plemię (Tribe).
 * NPC licytuje te zlecenia w metodzie decide() na podstawie odległości, ról i potrzeb.
 */
public class TribeJob implements java.io.Serializable {

    private static final long serialVersionUID = 1L;
    
    public Npc.Task task;
    public double priority;
    public double targetX, targetY;
    public boolean claimed;
    
    public TribeJob(Npc.Task task, double priority, double targetX, double targetY) {
        this.task = task;
        this.priority = priority;
        this.targetX = targetX;
        this.targetY = targetY;
        this.claimed = false;
    }
    
    @Override
    public String toString() {
        return task + "@" + (int) priority + (claimed ? "*" : "");
    }
}