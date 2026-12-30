package me.barbieloth.silentwars.momo;

import me.barbieloth.silentwars.blocks.MomoChargerBlock;
import me.barbieloth.silentwars.entity.MomoEntity;
import me.barbieloth.silentwars.momo.hardware.MomoGeneration;
import me.barbieloth.silentwars.momo.hardware.MomoPart;
import me.barbieloth.silentwars.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.pathfinder.Path;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class MomoMind {

    private static final int LOW = 15;
    private static final int READY = 90;
    private final MomoEntity momo;
    private final List<MomoMemory.Job> history = new ArrayList<>();
    private final List<MomoMemory.Hazard> hazards = new ArrayList<>();
    private GlobalPos charger;
    private int experience;
    private boolean returning;
    private int travelTicks;
    private long retryAt;
    private long reportAt;

    public MomoMind(MomoEntity momo) {
        this.momo = momo;
    }

    public MomoMemory snapshot() {
        return new MomoMemory(experience, Optional.ofNullable(charger), returning, history, hazards);
    }

    public void restore(MomoMemory memory) {
        experience = memory.experience();
        charger = memory.charger().orElse(null);
        returning = memory.returning() && charger != null;
        travelTicks = 0;
        retryAt = 0;
        history.clear();
        history.addAll(memory.history());
        hazards.clear();
        hazards.addAll(memory.hazards());
    }

    public MomoGeneration software() {
        return MomoPart.generation(momo.maintenance().getParts().getItem(MomoPart.HEAD.ordinal()));
    }

    public double speed() {
        int skill = Math.min(experience / 5, 2 * (software().ordinal() + 1));
        return 1.0 + skill * 0.04;
    }

    private GlobalPos here(BlockPos pos) {
        return new GlobalPos(momo.level().dimension(), pos.immutable());
    }

    public void bind(BlockPos pos) {
        if (returning) {
            momo.getNavigation().stop();
        }
        charger = here(pos);
        returning = false;
        travelTicks = 0;
        retryAt = 0;
    }

    private boolean available() {
        return charger != null && charger.dimension().equals(momo.level().dimension())
                && charger.pos().closerToCenterThan(momo.position(), MomoWork.RANGE)
                && momo.level().hasChunkAt(charger.pos())
                && momo.level().getBlockState(charger.pos()).is(ModBlocks.MOMO_CHARGER.get());
    }

    public boolean online() {
        return momo.level() instanceof ServerLevel level && available()
                && MomoChargerBlock.online(level, charger.pos());
    }

    public boolean docked() {
        return available() && momo.blockPosition().below().equals(charger.pos()) && momo.onGround();
    }

    public boolean returning() {
        return returning;
    }

    // Suspend the existing order, including its timeout, while travelling or charging.
    public boolean seekCharge() {
        if (charger == null || momo.isPassenger()) {
            returning = false;
            travelTicks = 0;
            return false;
        }
        long now = momo.level().getGameTime();
        if (!returning && (now < retryAt || momo.maintenance().getPercent() > LOW)) {
            return false;
        }
        if (!available() || momo.maintenance().getPercent() >= READY) {
            if (returning) {
                momo.getNavigation().stop();
            }
            returning = false;
            travelTicks = 0;
            retryAt = now + 20;
            return false;
        }
        returning = true;
        if (docked()) {
            momo.getNavigation().stop();
            travelTicks = 0;
            return true;
        }
        if (travelTicks++ % 20 == 0) {
            if (!momo.onGround() && !momo.isInWater() && travelTicks <= 40) {
                return true;
            }
            var path = momo.getNavigation().createPath(charger.pos().above(), 0);
            if (travelTicks > 400 || path == null || !path.canReach() || !safe(path)
                    || !momo.getNavigation().moveTo(path, 1.1)) {
                momo.getNavigation().stop();
                retryAt = now + 200;
                returning = false;
                travelTicks = 0;
                return false;
            }
        }
        return true;
    }

    public void rememberDanger() {
        var location = here(momo.blockPosition());
        hazards.removeIf(h -> h.location().equals(location));
        hazards.addFirst(new MomoMemory.Hazard(location, momo.level().getGameTime() + 2400));
        if (hazards.size() > MomoMemory.LIMIT) {
            hazards.removeLast();
        }
    }

    private boolean dangerous(BlockPos pos) {
        for (var h : hazards) {
            if (h.until() > momo.level().getGameTime() && h.location().dimension().equals(momo.level().dimension())
                    && h.location().pos().distSqr(pos) <= 4) {
                return true;
            }
        }
        return false;
    }

    boolean safe(Path path) {
        // Allow escape from a dangerous starting tile.
        boolean outside = !dangerous(momo.blockPosition());
        for (int i = path.getNextNodeIndex(); i < path.getNodeCount(); i++) {
            if (!dangerous(path.getNodePos(i))) {
                outside = true;
            } else if (outside) {
                return false;
            }
        }
        return true;
    }

    boolean accepts(ServerPlayer owner, GlobalPos mark) {
        if (mark == null) {
            return true;
        }
        if (momo.maintenance().getPercent() <= LOW || momo.getHealth() <= momo.getMaxHealth() * 0.25F
                || dangerous(mark.pos())) {
            owner.sendSystemMessage(Component.translatable("message.silentwars.work_risk"));
            return false;
        }
        return true;
    }

    void record(int action, String result, GlobalPos destination, List<BlockPos> route) {
        boolean learned = action != MomoWork.RETURN && result.equals("done");
        if (learned) {
            experience = Math.min(MomoMemory.MAX_XP, experience + (online() ? 2 : 1));
        }
        history.addFirst(new MomoMemory.Job(action, result, destination, learned ? route : List.of()));
        if (history.size() > MomoMemory.LIMIT) {
            history.removeLast();
        }
    }

    // Replan each leg. A remembered waypoint never authorizes access to a container.
    Path route(GlobalPos destination) {
        var navigation = momo.getNavigation();
        int depth = 4 * (software().ordinal() + 1);
        for (int i = 0; i < Math.min(history.size(), depth); i++) {
            var job = history.get(i);
            if (job.route().isEmpty() || !destination.equals(job.destination())) {
                continue;
            }
            for (var point : job.route()) {
                if (point.distSqr(destination.pos()) < momo.blockPosition().distSqr(destination.pos())
                        && point.distSqr(momo.blockPosition()) > 2 && point.closerToCenterThan(momo.position(), 12)
                        && momo.level().hasChunkAt(point)
                        && !dangerous(point)) {
                    var leg = navigation.createPath(point, 0);
                    if (leg != null && leg.canReach() && safe(leg)) {
                        return leg;
                    }
                    break;
                }
            }
            break;
        }
        return navigation.createPath(destination.pos(), 1);
    }

    public boolean report(ServerPlayer owner) {
        long now = momo.level().getGameTime();
        if (!momo.isOwner(owner) || now < reportAt) {
            return false;
        }
        reportAt = now + 40;
        hazards.removeIf(h -> h.until() <= now);
        owner.sendSystemMessage(Component.translatable("message.silentwars.mind", software().label, experience,
                Math.round(speed() * 100), hazards.size(), online() ? "✓" : "—",
                charger == null ? "—" : charger.dimension().identifier() + " " + charger.pos().toShortString()));
        for (var job : history.stream().limit(4).toList()) {
            owner.sendSystemMessage(Component.translatable("label.silentwars.work_task_" + job.action())
                    .append(" · " + job.destination().pos().toShortString() + " · ")
                    .append(Component.translatable("message.silentwars.work_" + job.result())));
        }
        return true;
    }
}
