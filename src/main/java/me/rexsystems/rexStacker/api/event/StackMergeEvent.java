package me.rexsystems.rexStacker.api.event;

import org.bukkit.entity.Entity;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/**
 * Called before one mob stack or item pile joins another. Cancel it to keep them apart.
 * Runs on the thread that owns both entities (the main thread on Paper, a region thread on Folia).
 */
public final class StackMergeEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Entity target;
    private final Entity source;
    private final int targetAmount;
    private final int sourceAmount;
    private final int resultAmount;
    private boolean cancelled;

    public StackMergeEvent(Entity target, Entity source, int targetAmount, int sourceAmount, int resultAmount) {
        super(false);
        this.target = target;
        this.source = source;
        this.targetAmount = targetAmount;
        this.sourceAmount = sourceAmount;
        this.resultAmount = resultAmount;
    }

    /** The stack that stays. */
    public Entity getTarget() {
        return target;
    }

    /** The stack that joins the target. It may not be in the world yet when it is still spawning. */
    public Entity getSource() {
        return source;
    }

    public int getTargetAmount() {
        return targetAmount;
    }

    public int getSourceAmount() {
        return sourceAmount;
    }

    /** Size of the target after the merge. */
    public int getResultAmount() {
        return resultAmount;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
