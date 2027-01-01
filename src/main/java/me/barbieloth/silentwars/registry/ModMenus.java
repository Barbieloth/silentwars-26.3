package me.barbieloth.silentwars.registry;

import me.barbieloth.silentwars.SilentWars;
import me.barbieloth.silentwars.menu.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import me.barbieloth.silentwars.menu.MomoActivationMenu;

public class ModMenus {

    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(
                    Registries.MENU,
                    SilentWars.MODID
            );

    public static final DeferredHolder<MenuType<?>, MenuType<me.barbieloth.silentwars.industry.GridMenu>> GRID_MENU =
            MENUS.register("grid_machine", () -> IMenuTypeExtension.create(me.barbieloth.silentwars.industry.GridMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<MomoRemoteMenu>> MOMO_REMOTE_MENU =
            MENUS.register("momo_remote", () -> IMenuTypeExtension.create(MomoRemoteMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<MomoCargoMenu>> MOMO_CARGO_MENU =
            MENUS.register("momo_cargo", () -> IMenuTypeExtension.create(MomoCargoMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<EnvelopeMenu>>
            ENVELOPE_MENU = MENUS.register(
            "envelope_menu",
            () -> IMenuTypeExtension.create(EnvelopeMenu::new)
    );
    public static final DeferredHolder<
            MenuType<?>, MenuType<DocumentMenu>> DOCUMENT_MENU =
            MENUS.register(
                    "document",
                    () -> IMenuTypeExtension.create(
                            DocumentMenu::new
                    )
            );
    public static final DeferredHolder<
            MenuType<?>, MenuType<StampEditorMenu>> STAMP_EDITOR_MENU =
            MENUS.register(
                    "stamp_editor",
                    () -> IMenuTypeExtension.create(
                            StampEditorMenu::new
                    )
            );
    public static final DeferredHolder<
            MenuType<?>, MenuType<SealPackEditorMenu>> SEAL_PACK_EDITOR_MENU =
            MENUS.register(
                    "seal_pack_editor",
                    () -> IMenuTypeExtension.create(
                            SealPackEditorMenu::new
                    )
            );
    public static final DeferredHolder<
            MenuType<?>,
            MenuType<TowerMenu>>
            TOWER_MENU =
            MENUS.register(
                    "tower_menu",
                    () -> IMenuTypeExtension.create(
                            TowerMenu::new
                    )
            );
    public static final DeferredHolder<
            MenuType<?>, MenuType<MoneyMenu>>
            MONEY_MENU = MENUS.register(
            "money_menu",
            () -> IMenuTypeExtension.create(
                    MoneyMenu::new
            )
    );
    public static final DeferredHolder<
            MenuType<?>,
            MenuType<MomoMenu>> MOMO_MENU =
            MENUS.register(
                    "momo_menu",
                    () -> IMenuTypeExtension.create(
                            MomoMenu::new
                    )
            );
    public static final DeferredHolder<
            MenuType<?>,
            MenuType<MomoActivationMenu>>
            MOMO_ACTIVATION_MENU = MENUS.register(
            "momo_activation",
            () -> IMenuTypeExtension.create(
                    MomoActivationMenu::new
            )
    );
    public static final DeferredHolder<
            MenuType<?>,
            MenuType<MomoServiceMenu>>
            MOMO_SERVICE_MENU = MENUS.register(
            "momo_service",
            () -> IMenuTypeExtension.create(
                    MomoServiceMenu::new
            )
    );
}
