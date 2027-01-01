package me.barbieloth.silentwars.industry;

import me.barbieloth.silentwars.registry.ModBlocks;
import me.barbieloth.silentwars.registry.ModItems;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class Industry {
    public enum Device {
        GENERATOR, SOLAR_PANEL, BATTERY_BANK, CRUSHER, ELECTRIC_FURNACE, WAFER_CUTTER,
        SPLICE, JUNCTION, WIRE_CLIP, DISCONNECT, INDUSTRIAL_LAMP, GRID_PORT,
        POST_INSULATOR, LINE_INSULATOR, HANGING_INSULATOR, WALL_INSULATOR, FEEDTHROUGH,
        CABLE_CLAMP, TERMINAL_STRIP, TRIPLE_SWITCH, BUSBAR, CROSSARM, CONTACTOR, SIGNAL_RELAY, CIRCUIT_BREAKER, AMMETER, VOLTMETER, WATTMETER,
        GRAPH_PLOTTER, CREATIVE_VOLTAGE_SOURCE, ELECTRONICS_ASSEMBLER, BOARD_TESTER, THERMAL_GENERATOR, GROUND_ROD, GRID_TRANSFORMER, ANALOG_BOARD_SOCKET;

        public boolean isolatedPairs() {
            return this == TERMINAL_STRIP || this == TRIPLE_SWITCH || this == CROSSARM;
        }

        public boolean switched() {
            return this == DISCONNECT || this == TRIPLE_SWITCH || this == CONTACTOR || this == SIGNAL_RELAY || this == CIRCUIT_BREAKER;
        }

        public boolean instrument() {
            return this == AMMETER || this == VOLTMETER || this == WATTMETER;
        }

        public boolean boardSocket() { return programmable() || this==ANALOG_BOARD_SOCKET; }

        public boolean programmable() {
            return this == SIGNAL_RELAY || this == CONTACTOR;
        }

        public boolean machine() {
            return switch (this) {
                case CRUSHER, ELECTRIC_FURNACE, WAFER_CUTTER, ELECTRONICS_ASSEMBLER, BOARD_TESTER -> true;
                default -> false;
            };
        }

        public int processingEnergy() {
            return switch (this) {
                case CRUSHER -> 40;
                case ELECTRONICS_ASSEMBLER -> 100;
                case BOARD_TESTER -> 45;
                default -> 60;
            };
        }

        public boolean fueledGenerator() { return this == GENERATOR || this == THERMAL_GENERATOR; }

        public boolean source() {
            return fueledGenerator() || this == SOLAR_PANEL || this == BATTERY_BANK || this == GRID_PORT
                    || this == CREATIVE_VOLTAGE_SOURCE;
        }

        public boolean conductor() {
            return switch (this) {
                case GENERATOR, THERMAL_GENERATOR, SOLAR_PANEL, BATTERY_BANK, CRUSHER, ELECTRIC_FURNACE, WAFER_CUTTER,
                        INDUSTRIAL_LAMP, GRID_PORT, GRAPH_PLOTTER, CREATIVE_VOLTAGE_SOURCE, ELECTRONICS_ASSEMBLER, BOARD_TESTER, GROUND_ROD, GRID_TRANSFORMER, ANALOG_BOARD_SOCKET -> false;
                default -> true;
            };
        }
    }

    public record Mineral(String name, String product) {}
    public static final List<Mineral> MINERALS = List.of(
            new Mineral("quartzite", "silicon"),
            new Mineral("bauxite", "aluminium_ingot"),
            new Mineral("cassiterite", "tin_ingot"),
            new Mineral("galena", "lead_ingot"),
            new Mineral("sphalerite", "zinc_ingot"),
            new Mineral("pentlandite", "nickel_ingot"),
            new Mineral("silver", "silver_ingot"),
            new Mineral("cobaltite", "cobalt_ingot"),
            new Mineral("wolframite", "tungsten_ingot"),
            new Mineral("graphite", "graphite_powder"),
            new Mineral("sulfur", "sulfur_powder"),
            new Mineral("spodumene", "lithium_carbonate"),
            new Mineral("ilmenite", "titanium_ingot")
    );

    private static final Map<String, DeferredItem<? extends Item>> ITEMS = new LinkedHashMap<>();
    private static final Map<Device, DeferredBlock<GridBlock>> DEVICES = new LinkedHashMap<>();

    public static void register() {
        for (Mineral mineral : MINERALS) {
            for (String prefix : List.of("", "deepslate_")) {
                String id = prefix + mineral.name + "_ore";
                var ore = ModBlocks.BLOCKS.registerBlock(id, Block::new, () -> BlockBehaviour.Properties.of()
                        .requiresCorrectToolForDrops().strength(prefix.isEmpty() ? 3 : 4.5F, 3)
                        .sound(prefix.isEmpty() ? SoundType.STONE : SoundType.DEEPSLATE));
                ITEMS.put(id, ModItems.ITEMS.registerSimpleBlockItem(ore));
            }
            part("raw_" + mineral.name);
            part("crushed_" + mineral.name);
            part(mineral.product);
        }
        for (String name : List.of(
                "copper_wire",
                "solder",
                "brass_ingot",
                "nichrome",
                "coil",
                "resistor",
                "capacitor",
                "diode",
                "transistor",
                "silicon_wafer",
                "circuit_board",
                "control_board",
                "relay",
                "fuse",
                "solar_cell",
                "battery_cell",
                "electric_motor",
                "filament",
                "ceramic_insulator",
                "etching_batch",
                "diode_batch",
                "transistor_batch",
                "pcb_mounting_batch",
                "unverified_control_board")) {
            part(name);
        }
        for (Cable c : Cable.values()) ITEMS.put(c.id,ModItems.ITEMS.registerItem(c.id,p -> new CableItem(p,c)));
        for (String board:List.of("logic_board","analog_board"))
            ITEMS.put(board,ModItems.ITEMS.registerItem(board,LogicBoardItem::new,p -> p.stacksTo(1)));
        for (String tool : List.of("overhead_tool", "surface_tool", "wire_cutters", "meter")) {
            ITEMS.put(tool, ModItems.ITEMS.registerItem(tool, GridTool::new, p -> p.stacksTo(1)));
        }
        var infrastructure = new java.util.ArrayList<>(List.of("power_pole", "steel_beam", "lattice_column", "station_base", "station_fence", "grid_cooling_fan"));
        for (var section:ThermalGenerator.Part.values()) infrastructure.add(section.id);
        for (String id : infrastructure) {
            var frame = ModBlocks.BLOCKS.registerBlock(id, p -> new StationFrame(p,id),
                    () -> BlockBehaviour.Properties.of().strength(3,8).sound(SoundType.METAL).noOcclusion());
            ITEMS.put(id, ModItems.ITEMS.registerSimpleBlockItem(frame));
        }
        for (Device kind : Device.values()) {
            String id = kind.name().toLowerCase(Locale.ROOT);
            var block = ModBlocks.BLOCKS.registerBlock(id, p -> kind == Device.WIRE_CLIP ? new GridBlock.Clip(p) :
                            GridGeometry.rotates(id) ? new GridBlock.Oriented(p,kind) : new GridBlock(p, kind),
                    () -> (kind == Device.SPLICE ? BlockBehaviour.Properties.of().noCollision().noLootTable() : BlockBehaviour.Properties.of()).strength(2.5F, 6).sound(SoundType.METAL)
                            .noOcclusion().pushReaction(PushReaction.IMMOVEABLE)
                            .lightLevel(state -> state.getValue(GridBlock.LIT) ? (kind == Device.INDUSTRIAL_LAMP ? 15 : 4) : 0));
            DEVICES.put(kind, block);
            if (kind == Device.CREATIVE_VOLTAGE_SOURCE) {
                ITEMS.put(id, ModItems.ITEMS.registerItem(id, properties -> new BlockItem(block.get(), properties) {
                    @Override
                    public InteractionResult place(BlockPlaceContext context) {
                        return context.getPlayer() != null && context.getPlayer().isCreative()
                                ? super.place(context) : InteractionResult.FAIL;
                    }
                }, properties -> properties.useBlockDescriptionPrefix()));
            } else if (kind != Device.SPLICE) {
                ITEMS.put(id, ModItems.ITEMS.registerSimpleBlockItem(block));
            }
        }
    }

    private static void part(String id) {
        ITEMS.put(id, ModItems.ITEMS.registerSimpleItem(id));
    }

    public static Item item(String name) {
        return ITEMS.get(name).get();
    }

    public static GridBlock block(Device kind) {
        return DEVICES.get(kind).get();
    }

    public static Block[] blocks() {
        return DEVICES.values().stream().map(DeferredBlock::get).toArray(Block[]::new);
    }

    public static void display(CreativeModeTab.Output output) {
        ITEMS.values().forEach(entry -> output.accept(entry.get()));
    }

    public record ElectronicsProcess(Device machine,String input,String product,int count) {}
    private static final List<ElectronicsProcess> ELECTRONICS = List.of(
            new ElectronicsProcess(Device.ELECTRONICS_ASSEMBLER,"etching_batch","circuit_board",4),
            new ElectronicsProcess(Device.ELECTRONICS_ASSEMBLER,"diode_batch","diode",8),
            new ElectronicsProcess(Device.ELECTRONICS_ASSEMBLER,"transistor_batch","transistor",6),
            new ElectronicsProcess(Device.ELECTRONICS_ASSEMBLER,"pcb_mounting_batch","unverified_control_board",2),
            new ElectronicsProcess(Device.BOARD_TESTER,"unverified_control_board","control_board",1)
    );

    public static List<ElectronicsProcess> electronicsProcesses(Device machine) {
        return ELECTRONICS.stream().filter(recipe -> recipe.machine==machine).toList();
    }

    private static ElectronicsProcess electronics(Device machine,Item input) {
        for (var recipe:ELECTRONICS) {
            if (recipe.machine==machine && item(recipe.input)==input) return recipe;
        }
        return null;
    }

    public static int productionCount(Device machine,Item input) {
        return switch (machine) {
            case CRUSHER -> 2;
            case WAFER_CUTTER -> 4;
            case ELECTRONICS_ASSEMBLER, BOARD_TESTER -> {
                var recipe=electronics(machine,input);
                yield recipe==null ? 0 : recipe.count;
            }
            default -> 1;
        };
    }

    public static Item process(Device machine, Item input) {
        if (machine == Device.ELECTRONICS_ASSEMBLER || machine == Device.BOARD_TESTER) {
            var recipe=electronics(machine,input);
            return recipe==null ? Items.AIR : item(recipe.product);
        }
        if (machine == Device.WAFER_CUTTER) {
            return input == item("silicon") ? item("silicon_wafer") : Items.AIR;
        }
        for (Mineral m : MINERALS) {
            if (machine == Device.CRUSHER && input == item("raw_" + m.name)) {
                return item("crushed_" + m.name);
            }
            if (machine == Device.ELECTRIC_FURNACE && input == item("crushed_" + m.name)) {
                return item(m.product);
            }
        }
        return Items.AIR;
    }

    private Industry() {}
}
