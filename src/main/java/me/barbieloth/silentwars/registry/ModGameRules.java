package me.barbieloth.silentwars.registry;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.serialization.Codec;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;
import net.minecraft.world.level.gamerules.GameRuleType;
import net.minecraft.world.level.gamerules.GameRuleTypeVisitor;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModGameRules {
    public static final DeferredRegister<GameRule<?>> RULES=DeferredRegister.create(Registries.GAME_RULE,"silentwars");
    public static final java.util.function.Supplier<GameRule<Boolean>> CLOSED_CIRCUITS =
            RULES.register("closed_circuits",() -> new GameRule<>(GameRuleCategory.MISC,GameRuleType.BOOL,
                    BoolArgumentType.bool(),GameRuleTypeVisitor::visitBoolean,Codec.BOOL,value -> value?1:0,
                    false,FeatureFlagSet.of()));

    private ModGameRules() {}
}
