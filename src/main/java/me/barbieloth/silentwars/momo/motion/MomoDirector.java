package momo.motion;

import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * Keep one instance per entity. Call update once per client simulation tick,
 * independent of the render frame rate. Forward a changed sequence to your
 * GeckoLib controller. No imports from a particular mod loader are required.
 */
public final class MomoDirector {
    public enum Mode { LOOP, ONCE, HOLD }
    public enum Clip {
        IDLE("idle", 88, 3, Mode.LOOP),
        IDLE_SWAY("idle_sway", 96, 3, Mode.ONCE),
        IDLE_CURIOUS("idle_curious", 72, 3, Mode.ONCE),
        IDLE_HAIR("idle_hair", 65, 3, Mode.ONCE),
        IDLE_HEADPHONES("idle_headphones", 57, 3, Mode.ONCE),
        IDLE_BOW("idle_bow", 54, 3, Mode.ONCE),
        IDLE_STRETCH("idle_stretch", 81, 3, Mode.ONCE),
        IDLE_BORED("idle_bored", 92, 3, Mode.ONCE),
        IDLE_SLEEPY("idle_sleepy", 107, 3, Mode.ONCE),
        IDLE_LOOK_SKY("idle_look_sky", 84, 3, Mode.ONCE),
        IDLE_DANCE("idle_dance", 96, 3, Mode.ONCE),
        IDLE_ATTENTION("idle_attention", 57, 3, Mode.ONCE),
        WALK("walk", 20, 3, Mode.LOOP),
        RUN("run", 13, 2, Mode.LOOP),
        RUN_HAPPY("run_happy", 15, 2, Mode.LOOP),
        SKIP("skip", 25, 3, Mode.LOOP),
        SNEAK("sneak", 33, 3, Mode.LOOP),
        JUMP("jump", 12, 1, Mode.HOLD),
        FALL("fall", 22, 2, Mode.LOOP),
        LAND("land", 13, 1, Mode.ONCE),
        SWIM("swim", 28, 5, Mode.LOOP),
        STOP("stop", 19, 2, Mode.ONCE),
        GREETING("greeting", 52, 3, Mode.ONCE),
        GOODBYE("goodbye", 71, 3, Mode.ONCE),
        HAPPY("happy", 47, 3, Mode.ONCE),
        SHY("shy", 79, 3, Mode.ONCE),
        HEADPAT("headpat", 64, 3, Mode.ONCE),
        HUG("hug", 72, 3, Mode.ONCE),
        LOVE("love", 74, 3, Mode.ONCE),
        SAD("sad", 82, 3, Mode.ONCE),
        ANGRY("angry", 61, 3, Mode.ONCE),
        SCARED("scared", 52, 1, Mode.ONCE),
        SURPRISED("surprised", 39, 1, Mode.ONCE),
        CONFUSED("confused", 68, 3, Mode.ONCE),
        YES("yes", 31, 2, Mode.ONCE),
        NO("no", 33, 2, Mode.ONCE),
        APOLOGIZE("apologize", 52, 3, Mode.ONCE),
        PROUD("proud", 57, 3, Mode.ONCE),
        BOOT_UP("boot_up", 72, 2, Mode.ONCE),
        SHUTDOWN("shutdown", 57, 3, Mode.HOLD),
        CHARGING("charging", 80, 3, Mode.LOOP),
        LOW_BATTERY("low_battery", 65, 3, Mode.LOOP),
        SCAN("scan", 77, 3, Mode.ONCE),
        GIVE_ITEM("give_item", 51, 3, Mode.ONCE),
        PICKUP("pickup", 41, 3, Mode.ONCE),
        SIT("sit", 72, 8, Mode.LOOP),
        HURT("hurt", 17, 1, Mode.ONCE),
        DEATH("death", 55, 2, Mode.HOLD);
        public final String animation;
        public final int ticks;
        public final int fadeTicks;
        public final Mode mode;
        Clip(String key, int ticks, int fadeTicks, Mode mode) {
            this.animation = "animation.momo." + key;
            this.ticks = ticks;
            this.fadeTicks = fadeTicks;
            this.mode = mode;
        }
    }
    public enum Layer {
        DRESS("dress", "dress_right", "dress_left", "cuff_right", "cuff_left"),
        SKIRT("skirt"),
        TIGHTS("tights_right", "tights_left", "tights_waist", "tights_shin_right", "tights_foot_right", "tights_shin_left", "tights_foot_left"),
        BOOTS("boots_right", "shoes_right", "boots_left", "shoes_left"),
        HEADSET("headset");
        public final List<String> bones;
        Layer(String... roots) { bones = List.of(roots); }
    }
    public record Cue(Clip clip, long sequence) {}
    private static final Clip[] QUIET = {
        Clip.IDLE_SWAY, Clip.IDLE_CURIOUS, Clip.IDLE_HAIR, Clip.IDLE_HEADPHONES,
        Clip.IDLE_BOW, Clip.IDLE_STRETCH, Clip.IDLE_BORED, Clip.IDLE_SLEEPY,
        Clip.IDLE_LOOK_SKY, Clip.IDLE_DANCE, Clip.IDLE_ATTENTION
    };
    private final Random rng;
    private final EnumSet<Layer> visible = EnumSet.allOf(Layer.class);
    private Cue cue = new Cue(Clip.IDLE, 0);
    private Clip lastGesture, pending;
    private int remaining, quietTime;
    private boolean randomAction;
    private boolean randomEnabled = true;

    public MomoDirector(long seed) {
        rng = new Random(seed);
        resetDelay();
    }
    public Cue current() { return cue; }
    public void setVisible(Layer layer, boolean show) {
        if (show) visible.add(layer);
        else visible.remove(layer);
    }
    public boolean visible(Layer layer) { return visible.contains(layer); }
    // Must be applied for every render, including visible bones, as renderers can be shared.
    public void applyVisibility(BiConsumer<String, Boolean> setVisible) {
        for (Layer layer : Layer.values())
            for (String bone : layer.bones) setVisible.accept(bone, visible.contains(layer));
    }
    public void setRandomEnabled(boolean enabled) {
        randomEnabled = enabled;
        if (!enabled && randomAction) cancel();
    }
    public void cancel() {
        pending = null;
        randomAction = false;
        remaining = 0;
        resetDelay();
    }
    public void play(Clip oneShot) {
        if (oneShot.mode == Mode.LOOP) throw new IllegalArgumentException("Loop belongs in update()");
        pending = oneShot;
    }
    private void resetDelay() { quietTime = 100 + rng.nextInt(141); }
    private void start(Clip next, boolean restart) {
        if (restart || next != cue.clip()) cue = new Cue(next, cue.sequence()+1);
    }
    private boolean suitable(Clip candidate) {
        if (candidate == lastGesture) return false;
        if (candidate == Clip.IDLE_HEADPHONES && !visible(Layer.HEADSET)) return false;
        return candidate != Clip.IDLE_BOW || visible(Layer.DRESS);
    }
    /**
     * Pass a sustained state such as IDLE, WALK, SWIM or CHARGING each tick.
     * Use play() for an event. A held event ends on cancel() or another event.
     */
    public Cue update(Clip base) {
        if (base.mode != Mode.LOOP) throw new IllegalArgumentException("Base must be a loop");
        if (pending != null) {
            start(pending, true);
            remaining = pending.mode == Mode.HOLD ? -1 : pending.ticks;
            pending = null;
            randomAction = false;
            resetDelay();
        }
        if (randomAction && (base != Clip.IDLE ||
            (cue.clip() == Clip.IDLE_HEADPHONES && !visible(Layer.HEADSET)) ||
            (cue.clip() == Clip.IDLE_BOW && !visible(Layer.DRESS)))) cancel();
        if (remaining != 0) {
            if (remaining > 0) --remaining;
            return cue;
        }
        randomAction = false;
        if (base != Clip.IDLE) {
            if (cue.clip() != base) resetDelay();
            start(base, false);
        } else if (randomEnabled && --quietTime <= 0) {
            Clip next;
            do { next = QUIET[rng.nextInt(QUIET.length)]; } while (!suitable(next));
            lastGesture = next;
            start(next, true);
            randomAction = true;
            remaining = next.ticks - 1;
            resetDelay();
        } else start(Clip.IDLE,false);
        return cue;
    }
}
