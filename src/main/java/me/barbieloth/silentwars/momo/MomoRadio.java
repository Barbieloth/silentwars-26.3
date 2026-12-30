package me.barbieloth.silentwars.momo;

import me.barbieloth.silentwars.entity.MomoEntity;
import me.barbieloth.silentwars.items.RadioTier;
import me.barbieloth.silentwars.items.TransceiverItem;
import me.barbieloth.silentwars.momo.hardware.MomoPart;
import me.barbieloth.silentwars.registry.ModEntities;
import me.barbieloth.silentwars.service.RadioNetworkService;
import me.barbieloth.silentwars.service.SignalPropagationService;
import me.barbieloth.silentwars.signal.Frequency;
import me.barbieloth.silentwars.signal.Signal;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;

public final class MomoRadio {

    public record Link(int frequency, int percent, boolean relayed) {
        public static final Link OFFLINE = new Link(0, 0, false);
    }

    private static final int POWER_PARTS = (1 << MomoPart.CHEST.ordinal())
            | (1 << MomoPart.RIGHT_LEG.ordinal());

    private MomoRadio() {
    }

    public static boolean authorized(ServerPlayer owner, MomoEntity momo) {
        return owner.isAlive() && !owner.isSpectator() && momo.isAlive()
                && owner.level() == momo.level() && momo.isOwner(owner)
                && momo.isAccessKey(owner.getMainHandItem())
                && owner.getOffhandItem().getItem() instanceof TransceiverItem;
    }

    // Resolve the key once on open, never from a client-provided entity id.
    public static MomoEntity find(ServerPlayer owner) {
        var matches = new ArrayList<MomoEntity>(2);
        owner.level().getEntities(ModEntities.MOMO.get(), entity -> authorized(owner, entity), matches, 2);
        return matches.size() == 1 ? matches.getFirst() : null;
    }

    public static int frequency(ServerPlayer owner) {
        var stack = owner.getOffhandItem();
        if (!(stack.getItem() instanceof TransceiverItem radio)) {
            return -1;
        }
        int frequency = radio.getFrequency(stack);
        if (radio.tier() == RadioTier.SIMPLE) {
            int channel = TransceiverItem.getChannel(stack);
            if (channel < 1 || channel > TransceiverItem.MAX_CHANNEL) {
                return -1;
            }
        } else if (!radio.tier().allows(frequency / Frequency.STEPS)) {
            return -1;
        }
        return frequency == Frequency.ofChannel(8) ? -1 : frequency;
    }

    // Guide long approaches in short, loaded segments rather than pathfinding across the radio range.
    public static boolean approach(ServerPlayer owner, MomoEntity momo, double speed) {
        if (link(owner, momo).percent() == 0) {
            momo.getNavigation().stop();
            return false;
        }
        var delta = owner.position().subtract(momo.position());
        var step = momo.position().add(delta.normalize().scale(Math.min(12, delta.length())));
        var waypoint = BlockPos.containing(step);
        if (!owner.level().hasChunkAt(waypoint)) {
            momo.getNavigation().stop();
            return false;
        }
        var path = momo.getNavigation().createPath(waypoint, 1);
        return path != null && momo.getNavigation().moveTo(path, speed);
    }

    public static Link link(ServerPlayer owner, MomoEntity momo) {
        if (!authorized(owner, momo)) {
            return Link.OFFLINE;
        }
        int frequency = frequency(owner);
        var service = momo.maintenance();
        if (frequency < 0 || service.getEnergy() <= 0
                || (service.getInstalledMask() & POWER_PARTS) != POWER_PARTS
                || (service.getBrokenMask() & POWER_PARTS) != 0) {
            return Link.OFFLINE;
        }

        double sender = Signal.reach(owner.getOffhandItem());
        double receiver = RadioTier.SIMPLE.getRange();
        double direct = SignalPropagationService.linkQuality(owner.level(), owner.getEyePosition(),
                momo.getEyePosition(), sender, receiver);
        double relay = 0;
        if (direct < 1.0) {
            var transmission = RadioNetworkService.prepareTransmission(owner, frequency, sender);
            relay = RadioNetworkService.relayQuality(momo, receiver, transmission);
        }
        double quality = Math.max(direct, relay);
        return quality <= 0 ? Link.OFFLINE
                : new Link(frequency, Math.max(1, (int) Math.round(100 * quality)), relay > direct);
    }
}
