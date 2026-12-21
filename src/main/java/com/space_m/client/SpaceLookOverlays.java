package com.space_m.client;

import java.util.ArrayList;
import java.util.List;

import com.hbm_m.api.fluids.FluidLocalization;
import com.hbm_m.interfaces.ILookOverlay;
import com.hbm_m.interfaces.IMultiblockPart;
import com.hbm_m.inventory.fluid.FluidType;
import com.hbm_m.inventory.fluid.ModFluids;
import com.hbm_m.inventory.fluid.tank.FluidTank;
import com.hbm_m.inventory.material.Mats;
import com.hbm_m.inventory.material.Mats.MaterialStack;
import com.hbm_m.item.ModItems;
import com.hbm_m.util.BobMathUtil;
import com.space_m.celestial.AstronomyUtil;
import com.space_m.celestial.CelestialBody;
import com.space_m.celestial.trait.CBT_Atmosphere;
import com.space_m.celestial.trait.CBT_Atmosphere.FluidEntry;
import com.space_m.lifesupport.BlockAirPump;
import com.space_m.lifesupport.BlockAirScrubber;
import com.space_m.lifesupport.BlockAlgaeFilm;
import com.space_m.lifesupport.TileEntityAirPump;
import com.space_m.lifesupport.TileEntityAirScrubber;
import com.space_m.lifesupport.TileEntityAlgaeFilm;
import com.space_m.lifesupport.client.LookOverlayText;
import com.space_m.lifesupport.client.LookOverlayText;
import com.space_m.machine.atmo.AtmoFluids;
import com.space_m.machine.atmo.AtmoTowerBlock;
import com.space_m.machine.atmo.AtmoTowerBlockEntity;
import com.space_m.machine.atmo.AtmosphereEditorBlock;
import com.space_m.machine.atmo.AtmosphereEditorBlockEntity;
import com.space_m.machine.atmo.AtmosphericCompressorBlock;
import com.space_m.machine.atmo.AtmosphericCompressorBlockEntity;
import com.space_m.machine.atmo.AtmosphericEmitterBlock;
import com.space_m.machine.atmo.AtmosphericEmitterBlockEntity;
import com.space_m.machine.chem.BlockDummyableBeam;
import com.space_m.machine.chem.ChemUtil;
import com.space_m.machine.chem.MachineAlkylation;
import com.space_m.machine.chem.MachineCryoDistill;
import com.space_m.machine.chem.MachineHydroponic;
import com.space_m.machine.chem.MachineVacuumCircuit;
import com.space_m.machine.chem.TileEntityHydroponic;
import com.space_m.machine.chem.TileEntityMachineAlkylation;
import com.space_m.machine.chem.TileEntityMachineCryoDistill;
import com.space_m.machine.chem.TileEntityMachineVacuumCircuit;
import com.space_m.machine.chem.client.ChemClientUtil;
import com.space_m.machine.dyson.MachineDysonConverterAnatmogenesis;
import com.space_m.machine.dyson.MachineDysonLauncher;
import com.space_m.machine.dyson.MachineDysonReceiver;
import com.space_m.machine.dyson.TileEntityDysonConverterAnatmogenesis;
import com.space_m.machine.dyson.TileEntityDysonLauncher;
import com.space_m.machine.dyson.TileEntityDysonReceiver;
import com.space_m.machine.mining.MachineGasDock;
import com.space_m.machine.mining.MachineMagma;
import com.space_m.machine.mining.TileEntityMachineGasDock;
import com.space_m.machine.mining.TileEntityMachineMagma;
import com.space_m.machine.misc.MachineRadiator;
import com.space_m.machine.misc.TileEntityRadiator;
import com.space_m.orbit.BlockOrbitalStation;
import com.space_m.orbit.IPropulsion;
import com.space_m.orbit.OrbitalStation;
import com.space_m.orbit.OrbitalStation.StationState;
import com.space_m.orbit.client.StationOverlay;
import com.space_m.orbit.propulsion.BlockOrbitalStationComputer;
import com.space_m.orbit.propulsion.BlockOrbitalStationLauncher;
import com.space_m.orbit.propulsion.MachineHTR3;
import com.space_m.orbit.propulsion.MachineHTRF4;
import com.space_m.orbit.propulsion.MachineHTRFNeo;
import com.space_m.orbit.propulsion.MachineXenonThruster;
import com.space_m.orbit.propulsion.PropulsionUtil;
import com.space_m.orbit.propulsion.TileEntityMachineHTR3;
import com.space_m.orbit.propulsion.TileEntityMachineHTRF4;
import com.space_m.orbit.propulsion.TileEntityMachineHTRNeo;
import com.space_m.orbit.propulsion.TileEntityOrbitalStationComputer;
import com.space_m.orbit.propulsion.TileEntityOrbitalStationLauncher;
import com.space_m.orbit.propulsion.TileEntityXenonThruster;
import com.space_m.orbit.propulsion.client.PropulsionClientEffects;
import com.space_m.rocket.MachineRocketAssemblyBlock;
import com.space_m.rocket.pad.LaunchPadRocket;
import com.space_m.rocket.pad.TileEntityLaunchPadRocket;

import dev.architectury.event.events.client.ClientGuiEvent;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Client-only crosshair HUD overlays for Space blocks (moved out of common {@code Block} classes
 * so server-side reflection never touches {@code GuiGraphics}).
 */
public final class SpaceLookOverlays {

    private SpaceLookOverlays() {}

    public static void init() {
        ClientGuiEvent.RENDER_HUD.register((guiGraphics, tickDelta) -> render(guiGraphics));
    }

    public static void render(GuiGraphics guiGraphics) {
        if (!com.hbm_m.config.ClientConfig.doddRbmkDiagnostic) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null) return;
        HitResult hr = mc.hitResult;
        Level level = mc.level;
        if (hr == null || level == null || hr.getType() != HitResult.Type.BLOCK) return;
        if (mc.player.getMainHandItem().getItem() instanceof ILookOverlay) return;

        BlockPos pos = ((BlockHitResult) hr).getBlockPos();
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof IMultiblockPart part) {
            BlockPos controllerPos = part.getControllerPos();
            if (controllerPos == null) return;
            pos = controllerPos;
        }

        Block block = level.getBlockState(pos).getBlock();
        if (block instanceof BlockDummyableBeam beam) {
            BlockPos core = beam.findCore(level, pos);
            if (core == null) return;
            pos = core;
            block = level.getBlockState(pos).getBlock();
        }

        if (block instanceof BlockAirPump pump) {
            renderAirPump(guiGraphics, level, pos, pump);
        } else if (block instanceof BlockAirScrubber scrubber) {
            renderAirScrubber(guiGraphics, level, pos, scrubber);
        } else if (block instanceof BlockAlgaeFilm film) {
            renderAlgaeFilm(guiGraphics, level, pos, film);
        } else if (block instanceof BlockOrbitalStationLauncher launcher) {
            renderOrbitalStationLauncher(guiGraphics, level, pos, launcher);
        } else if (block instanceof BlockOrbitalStation station) {
            StationOverlay.print(station, guiGraphics, level, pos);
        } else if (block instanceof MachineRocketAssemblyBlock assembly) {
            renderRocketAssembly(guiGraphics, level, assembly);
        } else if (block instanceof AtmosphereEditorBlock editor) {
            renderAtmosphereEditor(guiGraphics, level, pos, editor);
        } else if (block instanceof AtmosphericCompressorBlock comp) {
            renderAtmosphericCompressor(guiGraphics, level, pos, comp);
        } else if (block instanceof AtmosphericEmitterBlock emitter) {
            renderAtmosphericEmitter(guiGraphics, level, pos, emitter);
        } else if (block instanceof AtmoTowerBlock tower) {
            renderAtmoTower(guiGraphics, level, pos, tower);
        } else if (block instanceof MachineAlkylation alk) {
            renderAlkylation(guiGraphics, level, pos, alk);
        } else if (block instanceof MachineCryoDistill cryo) {
            renderCryoDistill(guiGraphics, level, pos, cryo);
        } else if (block instanceof MachineHydroponic hydro) {
            renderHydroponic(guiGraphics, level, pos, hydro);
        } else if (block instanceof MachineVacuumCircuit vac) {
            renderVacuumCircuit(guiGraphics, level, pos, vac);
        } else if (block instanceof MachineDysonConverterAnatmogenesis conv) {
            renderDysonAnatmogenesis(guiGraphics, level, pos, conv);
        } else if (block instanceof MachineDysonLauncher dysonLauncher) {
            renderDysonLauncher(guiGraphics, level, pos, dysonLauncher);
        } else if (block instanceof MachineDysonReceiver dysonReceiver) {
            renderDysonReceiver(guiGraphics, level, pos, dysonReceiver);
        } else if (block instanceof MachineGasDock gasDock) {
            renderGasDock(guiGraphics, level, pos, gasDock);
        } else if (block instanceof MachineMagma magma) {
            renderMagma(guiGraphics, level, pos, magma);
        } else if (block instanceof MachineRadiator radiator) {
            renderRadiator(guiGraphics, level, pos, radiator);
        } else if (block instanceof BlockOrbitalStationComputer computer) {
            renderOrbitalComputer(guiGraphics, level, pos, computer);
        } else if (block instanceof MachineHTR3 htr3) {
            renderHTR3(guiGraphics, level, pos, htr3);
        } else if (block instanceof MachineHTRF4 htrf4) {
            renderHTRF4(guiGraphics, level, pos, htrf4);
        } else if (block instanceof MachineHTRFNeo htrNeo) {
            renderHTRNeo(guiGraphics, level, pos, htrNeo);
        } else if (block instanceof MachineXenonThruster xenon) {
            renderXenonThruster(guiGraphics, level, pos, xenon);
        } else if (block instanceof LaunchPadRocket pad) {
            renderLaunchPad(guiGraphics, level, pos, pad);
        }
    }

    private static void printGeneric(GuiGraphics g, Block block, List<Component> text) {
        LookOverlayText.print(g, Component.translatable(block.getDescriptionId()), 0xffff00, 0x404000, text);
    }

    private static void renderAirPump(GuiGraphics guiGraphics, Level world, BlockPos pos, BlockAirPump block) {
        if (!(world.getBlockEntity(pos) instanceof TileEntityAirPump pump)) return;
        CBT_Atmosphere atmosphere = pump.currentAtmosphere;
        List<Component> text = new ArrayList<>();
        text.add(FluidLocalization.nameFromFluidId(BuiltInRegistries.FLUID.getKey(pump.tank.getTankType())).copy()
                .append(": " + pump.tank.getFill() + "/" + pump.tank.getMaxFill() + "mB"));

        int blink = BobMathUtil.getBlink() ? 0xff0000 : 0xffff00;
        if (pump.tank.getFill() <= 10) {
            text.add(Component.literal("! ! ! ").append(Component.translatable("atmosphere.noTank")).append(" ! ! !")
                    .withStyle(s -> s.withColor(TextColor.fromRgb(blink))));
        } else if (!pump.hasSeal()) {
            text.add(Component.literal("! ! ! ").append(Component.translatable("atmosphere.noSeal")).append(" ! ! !")
                    .withStyle(s -> s.withColor(TextColor.fromRgb(blink))));
        }

        text.add(Component.translatable("atmosphere.name").append(": "));
        boolean hasPressure = false;
        if (atmosphere != null) {
            for (FluidEntry entry : atmosphere.fluids) {
                if (entry.pressure > 0.01) {
                    double pressure = BobMathUtil.roundDecimal(entry.pressure, 3);
                    text.add(Component.literal(" - ").append(FluidLocalization.nameFromFluidId(entry.fluid))
                            .append(" - " + pressure + "atm").withStyle(ChatFormatting.AQUA));
                    hasPressure = true;
                }
            }
        }
        if (!hasPressure) {
            text.add(Component.literal(" - ").append(Component.translatable("atmosphere.vacuum")).withStyle(ChatFormatting.AQUA));
        }
        if (pump.isRecycling()) {
            text.add(Component.translatable("atmosphere.recycling").withStyle(ChatFormatting.GREEN));
        }
        LookOverlayText.print(guiGraphics, Component.translatable(block.getDescriptionId()), 0xffff00, 0x404000, text);
    }

    private static void renderAirScrubber(GuiGraphics guiGraphics, Level world, BlockPos pos, BlockAirScrubber block) {
        if (!(world.getBlockEntity(pos) instanceof TileEntityAirScrubber scrubber)) return;
        List<Component> text = new ArrayList<>();
        text.add(Component.literal("Power: " + BobMathUtil.getShortNumber(scrubber.getPower()) + "HE")
                .withStyle(scrubber.getPower() <= 200 ? ChatFormatting.RED : ChatFormatting.GREEN));
        text.add(Component.empty()
                .append(Component.literal("<- ").withStyle(ChatFormatting.RED))
                .append(FluidLocalization.nameFromFluidId(BuiltInRegistries.FLUID.getKey(scrubber.tank.getTankType())))
                .append(": " + scrubber.tank.getFill() + "/" + scrubber.tank.getMaxFill() + "mB"));
        LookOverlayText.print(guiGraphics, Component.translatable(block.getDescriptionId()), 0xffff00, 0x404000, text);
    }

    private static void renderAlgaeFilm(GuiGraphics guiGraphics, Level world, BlockPos pos, BlockAlgaeFilm block) {
        if (!(world.getBlockEntity(pos) instanceof TileEntityAlgaeFilm film)) return;
        List<Component> text = new ArrayList<>();
        if (!film.canOperate) {
            int blink = BobMathUtil.getBlink() ? 0xff0000 : 0xffff00;
            text.add(Component.literal("! ! ! ").append(Component.translatable("atmosphere.noGravity")).append(" ! ! !")
                    .withStyle(s -> s.withColor(TextColor.fromRgb(blink))));
        }
        text.add(Component.empty().append(Component.literal("-> ").withStyle(ChatFormatting.GREEN))
                .append(FluidLocalization.nameFromFluidId(BuiltInRegistries.FLUID.getKey(film.tanks[0].getTankType())))
                .append(": " + film.tanks[0].getFill() + "/" + film.tanks[0].getMaxFill() + "mB"));
        text.add(Component.empty().append(Component.literal("<- ").withStyle(ChatFormatting.RED))
                .append(FluidLocalization.nameFromFluidId(BuiltInRegistries.FLUID.getKey(film.tanks[1].getTankType())))
                .append(": " + film.tanks[1].getFill() + "/" + film.tanks[1].getMaxFill() + "mB"));
        LookOverlayText.print(guiGraphics, Component.translatable(block.getDescriptionId()), 0xffff00, 0x404000, text);
    }

    private static void renderOrbitalStationLauncher(GuiGraphics g, Level world, BlockPos pos, BlockOrbitalStationLauncher block) {
        if (!CelestialBody.inOrbit(world)) {
            List<Component> text = new ArrayList<>();
            text.add(PropulsionUtil.blinkWarning("atmosphere.noOrbit"));
            printGeneric(g, block, text);
            return;
        }
        if (!(world.getBlockEntity(pos) instanceof TileEntityOrbitalStationLauncher pad)) return;
        List<Component> text = new ArrayList<>();
        if (pad.hasDocked) {
            if (!pad.hasRider) {
                text.add(Component.translatable("station.enterRocket"));
            } else {
                text.add(Component.translatable("station.occupiedRocket").withStyle(ChatFormatting.YELLOW));
            }
            printGeneric(g, block, text);
            return;
        }
        if (pad.rocket == null || !pad.rocket.validate()) return;
        text.add(Component.literal("Required fuels:"));
        for (FluidTank tank : pad.tanks) {
            if (tank.getTankType() == ModFluids.NONE.getSource()) continue;
            text.add(PropulsionUtil.tankLine(tank, true));
        }
        if (pad.solidFuel.max > 0) {
            text.add(Component.literal("-> ").withStyle(ChatFormatting.GREEN)
                    .append(Component.translatable(ModItems.ROCKET_FUEL.get().getDescriptionId()).withStyle(ChatFormatting.RESET))
                    .append(Component.literal(": " + pad.solidFuel.level + "/" + pad.solidFuel.max + "kg").withStyle(ChatFormatting.RESET)));
        }
        if (text.size() <= 1) return;
        printGeneric(g, block, text);
    }

    private static void renderRocketAssembly(GuiGraphics g, Level world, MachineRocketAssemblyBlock block) {
        if (CelestialBody.inOrbit(world)) {
            List<Component> text = new ArrayList<>();
            text.add(Component.literal("! ! ! ").append(Component.translatable("atmosphere.yesOrbit")).append(" ! ! !")
                    .withStyle(s -> s.withColor(BobMathUtil.getBlink() ? 0xff0000 : 0xffff00)));
            printGeneric(g, block, text);
        }
    }

    private static void renderAtmosphereEditor(GuiGraphics g, Level world, BlockPos pos, AtmosphereEditorBlock block) {
        if (CelestialBody.inOrbit(world)) return;
        if (!(world.getBlockEntity(pos) instanceof AtmosphereEditorBlockEntity editor)) return;
        CBT_Atmosphere atmosphere = CelestialBody.getTrait(world, CBT_Atmosphere.class);
        double pressure = atmosphere != null ? atmosphere.getPressure(AtmoFluids.id(editor.getFluid())) : 0;
        if (pressure < 0.0001) pressure = 0;
        pressure = Math.round(pressure * 1_000.0) / 1_000.0;
        List<Component> text = new ArrayList<>();
        text.add(Component.literal("State: " + (editor.isOn() ? "RUNNING" : "OFF")));
        text.add(Component.literal("Current gas: ").append(FluidType.forFluid(editor.getFluid()).getLocalizedName()).append(" - " + pressure));
        text.add(Component.literal("Current mode: " + (editor.isEmitting() ? "EMITTING" : "CAPTURING")));
        text.add(Component.literal("Current throughput: " + Math.pow(10, editor.getThroughputFactor()) / AstronomyUtil.MB_PER_ATM));
        printGeneric(g, block, text);
    }

    private static void renderAtmosphericCompressor(GuiGraphics g, Level world, BlockPos pos, AtmosphericCompressorBlock block) {
        if (!(world.getBlockEntity(pos) instanceof AtmosphericCompressorBlockEntity tower)) return;
        List<Component> text = new ArrayList<>();
        if (!CelestialBody.hasTrait(world, CBT_Atmosphere.class)) {
            text.add(Component.literal("ERROR: ").withStyle(ChatFormatting.RED)
                    .append(Component.literal("CANNOT COLLECT IN VACUUM").withStyle(ChatFormatting.RESET)));
        } else {
            text.add(Component.literal("Power: " + BobMathUtil.getShortNumber(tower.getEnergyStored()) + "HE")
                    .withStyle(tower.getEnergyStored() < tower.getMaxEnergyStored() / 20 ? ChatFormatting.RED : ChatFormatting.GREEN));
            text.add(Component.literal("<- ").withStyle(ChatFormatting.RED)
                    .append(Component.literal("").withStyle(ChatFormatting.RESET)
                            .append(FluidType.forFluid(tower.tank.getTankType()).getLocalizedName())
                            .append(": " + tower.tank.getFill() + "/" + tower.tank.getMaxFill() + "mB")));
        }
        printGeneric(g, block, text);
    }

    private static void renderAtmosphericEmitter(GuiGraphics g, Level world, BlockPos pos, AtmosphericEmitterBlock block) {
        if (!(world.getBlockEntity(pos) instanceof AtmosphericEmitterBlockEntity drain)) return;
        List<Component> text = new ArrayList<>();
        text.add(Component.literal("Power: " + BobMathUtil.getShortNumber(drain.getEnergyStored()) + "HE")
                .withStyle(drain.getEnergyStored() < Math.max(drain.tank.getFill() / 2, 1) * 10L ? ChatFormatting.RED : ChatFormatting.GREEN));
        text.add(Component.literal("-> ").withStyle(ChatFormatting.GREEN)
                .append(Component.literal("").withStyle(ChatFormatting.RESET)
                        .append(FluidType.forFluid(drain.tank.getTankType()).getLocalizedName())
                        .append(": " + drain.tank.getFill() + "/" + drain.tank.getMaxFill() + "mB")));
        printGeneric(g, block, text);
    }

    private static void renderAtmoTower(GuiGraphics g, Level world, BlockPos pos, AtmoTowerBlock block) {
        if (!(world.getBlockEntity(pos) instanceof AtmoTowerBlockEntity tower)) return;
        List<Component> text = new ArrayList<>();
        text.add(Component.literal("Power: " + BobMathUtil.getShortNumber(tower.getEnergyStored()) + "HE")
                .withStyle(tower.getEnergyStored() < tower.getMaxEnergyStored() / 20 ? ChatFormatting.RED : ChatFormatting.GREEN));
        for (int i = 0; i < tower.tanks.length; i++) {
            FluidTank tank = tower.tanks[i];
            text.add((i < 1 ? Component.literal("-> ").withStyle(ChatFormatting.GREEN) : Component.literal("<- ").withStyle(ChatFormatting.RED))
                    .append(Component.literal("").withStyle(ChatFormatting.RESET)
                            .append(FluidType.forFluid(tank.getTankType()).getLocalizedName())
                            .append(": " + tank.getFill() + "/" + tank.getMaxFill() + "mB")));
        }
        printGeneric(g, block, text);
    }

    private static void renderAlkylation(GuiGraphics g, Level world, BlockPos pos, MachineAlkylation block) {
        if (!(world.getBlockEntity(pos) instanceof TileEntityMachineAlkylation alkylation)) return;
        List<Component> text = ChemUtil.lines();
        text.add(ChemUtil.powerLine(alkylation.getEnergyStored(), alkylation.getEnergyStored() < alkylation.getMaxEnergyStored() / 20));
        for (int i = 0; i < alkylation.tanks.length; i++) {
            if (ChemUtil.isNone(alkylation.tanks[i].getTankType())) continue;
            text.add(ChemUtil.tankLine(alkylation.tanks[i], i < 2));
        }
        printGeneric(g, block, text);
    }

    private static void renderCryoDistill(GuiGraphics g, Level world, BlockPos pos, MachineCryoDistill block) {
        if (!(world.getBlockEntity(pos) instanceof TileEntityMachineCryoDistill distill)) return;
        BlockPos hit = ChemClientUtil.lookedAtBlock();
        if (hit == null) return;
        Direction dir = ChemUtil.dir(distill.getBlockState());
        List<Component> text = ChemUtil.lines();
        if (ChemUtil.offset(pos, dir, -1, -2, -2).equals(hit)) {
            text.add(ChemUtil.arrowLine(ChemUtil.fluidName(distill.tanks[0].getTankType()), true));
        }
        if (ChemUtil.offset(pos, dir, -2, -2, -2).equals(hit)) {
            text.add(ChemUtil.arrowLine(Component.literal("Power"), true));
        }
        if (ChemUtil.offset(pos, dir, 3, -2, -2).equals(hit)
                || ChemUtil.offset(pos, dir, 3, -1, -2).equals(hit)
                || ChemUtil.offset(pos, dir, 3, 1, -2).equals(hit)
                || ChemUtil.offset(pos, dir, 3, 2, -2).equals(hit)) {
            for (int i = 1; i < 5; i++) text.add(ChemUtil.arrowLine(ChemUtil.fluidName(distill.tanks[i].getTankType()), false));
        }
        if (!text.isEmpty()) printGeneric(g, block, text);
    }

    private static void renderHydroponic(GuiGraphics g, Level world, BlockPos pos, MachineHydroponic block) {
        if (!(world.getBlockEntity(pos) instanceof TileEntityHydroponic hydro)) return;
        List<Component> text = ChemUtil.lines();
        text.add(ChemUtil.powerLine(hydro.getEnergyStored(), hydro.getEnergyStored() <= 200));
        text.add(ChemUtil.tankLine(hydro.tanks[0], true));
        text.add(ChemUtil.tankLine(hydro.tanks[1], false));
        printGeneric(g, block, text);
    }

    private static void renderVacuumCircuit(GuiGraphics g, Level world, BlockPos pos, MachineVacuumCircuit block) {
        if (!(world.getBlockEntity(pos) instanceof TileEntityMachineVacuumCircuit machine)) return;
        List<Component> text = ChemUtil.lines();
        if (!machine.canOperate) text.add(ChemUtil.blinkWarning("atmosphere.noAir"));
        if (!text.isEmpty()) printGeneric(g, block, text);
    }

    private static void renderDysonAnatmogenesis(GuiGraphics g, Level world, BlockPos pos, MachineDysonConverterAnatmogenesis block) {
        if (!(world.getBlockEntity(pos) instanceof TileEntityDysonConverterAnatmogenesis converter)) return;
        CBT_Atmosphere atmosphere = CelestialBody.getTrait(world, CBT_Atmosphere.class);
        double pressure = atmosphere != null ? atmosphere.getPressure(AtmoFluids.id(converter.fluid)) : 0;
        if (pressure < 0.0001) pressure = 0;
        pressure = Math.round(pressure * 1_000.0) / 1_000.0;
        List<Component> text = new ArrayList<>();
        text.add(Component.literal("Current rate: " + ((double) converter.gasProduced * 20 * 60 * 60 / AstronomyUtil.MB_PER_ATM) + "atm per hour"));
        text.add(Component.literal("Current gas: " + FluidLocalization.nameFromFluidId(AtmoFluids.id(converter.fluid)).getString() + " - " + pressure));
        text.add(Component.literal("Current mode: " + (converter.isEmitting ? "EMITTING" : "CAPTURING")));
        printGeneric(g, block, text);
    }

    private static void renderDysonLauncher(GuiGraphics g, Level world, BlockPos pos, MachineDysonLauncher block) {
        if (!(world.getBlockEntity(pos) instanceof TileEntityDysonLauncher launcher)) return;
        List<Component> text = new ArrayList<>();
        if (launcher.swarmId > 0) {
            text.add(Component.literal("ID: " + launcher.swarmId));
            text.add(Component.literal("Swarm: " + launcher.swarmCount + " members"));
            text.add(Component.literal("Power: " + BobMathUtil.getShortNumber(launcher.power()) + "HE")
                    .withStyle(launcher.power() < TileEntityDysonLauncher.MAX_POWER ? ChatFormatting.RED : ChatFormatting.GREEN));
        } else {
            text.add(Component.literal("No Satellite ID-Chip installed!"));
        }
        printGeneric(g, block, text);
    }

    private static void renderDysonReceiver(GuiGraphics g, Level world, BlockPos pos, MachineDysonReceiver block) {
        if (!(world.getBlockEntity(pos) instanceof TileEntityDysonReceiver receiver)) return;
        long energyOutput = 0;
        if (receiver.isReceiving && receiver.swarmConsumers > 0) {
            energyOutput = TileEntityDysonReceiver.getEnergyOutput(receiver.swarmCount) / receiver.swarmConsumers * 20;
        }
        List<Component> text = new ArrayList<>();
        if (receiver.swarmId > 0) {
            text.add(Component.literal("ID: " + receiver.swarmId));
            text.add(Component.literal("Swarm: " + receiver.swarmCount + " members"));
            text.add(Component.literal("Consumers: " + receiver.swarmConsumers + " consumers"));
            text.add(Component.literal("Power: " + BobMathUtil.getShortNumber(energyOutput) + "HE/s"));
        } else {
            text.add(Component.literal("No Satellite ID-Chip installed!"));
        }
        printGeneric(g, block, text);
    }

    private static void renderGasDock(GuiGraphics g, Level world, BlockPos pos, MachineGasDock block) {
        if (!(world.getBlockEntity(pos) instanceof TileEntityMachineGasDock tower)) return;
        List<Component> text = new ArrayList<>();
        for (int i = 0; i < tower.tanks.length; i++) text.add(ChemUtil.tankLine(tower.tanks[i], i >= 1));
        printGeneric(g, block, text);
    }

    private static void renderMagma(GuiGraphics g, Level world, BlockPos pos, MachineMagma block) {
        if (!(world.getBlockEntity(pos) instanceof TileEntityMachineMagma drill)) return;
        List<Component> text = new ArrayList<>();
        CelestialBody body = CelestialBody.getBody(world);
        if (!"moho".equals(body.name)) {
            text.add(ChemUtil.blinkLiteral("MUST BE ON MOHO"));
        } else if (!drill.validPosition) {
            text.add(ChemUtil.blinkLiteral("INSUFFICIENT LAVA FOUND"));
        } else {
            text.add(ChemUtil.powerLine(drill.getEnergyStored(), drill.getEnergyStored() < drill.consumption));
            for (int i = 0; i < drill.tanks.length; i++) text.add(ChemUtil.tankLine(drill.tanks[i], i == 0));
            for (MaterialStack sta : drill.liquids) {
                text.add(Component.translatable(sta.material.getUnlocalizedName())
                        .append(": " + Mats.formatAmount(sta.amount, false)).withStyle(ChatFormatting.YELLOW));
            }
        }
        printGeneric(g, block, text);
    }

    private static void renderRadiator(GuiGraphics g, Level world, BlockPos pos, MachineRadiator block) {
        if (!(world.getBlockEntity(pos) instanceof TileEntityRadiator tower)) return;
        List<Component> text = new ArrayList<>();
        if (!tower.vacuumOptimised) {
            CBT_Atmosphere atmosphere = CelestialBody.getTrait(world, CBT_Atmosphere.class);
            if (CelestialBody.inOrbit(world) || atmosphere == null || atmosphere.getPressure() < 0.01) {
                text.add(PropulsionUtil.blinkWarning("atmosphere.noVacuum"));
            }
        }
        for (int i = 0; i < tower.tanks.length; i++) text.add(PropulsionUtil.tankLine(tower.tanks[i], i < 1));
        printGeneric(g, block, text);
    }

    private static void renderOrbitalComputer(GuiGraphics g, Level world, BlockPos pos, BlockOrbitalStationComputer block) {
        if (!CelestialBody.inOrbit(world)) {
            List<Component> text = new ArrayList<>();
            text.add(PropulsionUtil.blinkWarning("atmosphere.noOrbit"));
            printGeneric(g, block, text);
            return;
        }
        if (!(world.getBlockEntity(pos) instanceof TileEntityOrbitalStationComputer computer)) return;
        OrbitalStation station = OrbitalStation.clientStation();
        double progress = station.getUnscaledProgress(0);
        List<Component> text = new ArrayList<>();
        if (!station.hasEngines) {
            text.add(Component.literal("No engines available").withStyle(ChatFormatting.RED));
        } else if (station.errorsAt.size() > 0) {
            for (BlockPos errorAt : station.errorsAt) {
                BlockEntity error = world.getBlockEntity(errorAt);
                if (!(error instanceof IPropulsion engine)) continue;
                List<Component> errors = new ArrayList<>();
                engine.addErrors(errors);
                if (!errors.isEmpty()) {
                    text.add(Component.translatable(error.getBlockState().getBlock().getDescriptionId()).withStyle(ChatFormatting.RED));
                    text.addAll(errors);
                }
            }
        } else if (progress > 0) {
            if (station.state == StationState.LEAVING) {
                text.add(Component.translatable("station.engage").append(": ").withStyle(ChatFormatting.AQUA)
                        .append(Component.translatable("body." + station.target.name).withStyle(ChatFormatting.RESET)));
            } else if (station.state == StationState.ARRIVING) {
                text.add(Component.translatable("station.disengage").withStyle(ChatFormatting.AQUA));
            } else {
                text.add(Component.translatable("station.travelling").append(": ").withStyle(ChatFormatting.AQUA)
                        .append(Component.translatable("body." + station.target.name).withStyle(ChatFormatting.RESET)));
            }
            text.add(Component.translatable("station.progress").append(": ").withStyle(ChatFormatting.AQUA)
                    .append(Component.literal(Math.round(progress * 100) + "%").withStyle(ChatFormatting.RESET)));
        } else if (computer.hasDrive) {
            if (PropulsionClientEffects.hasMainHandItem()) {
                text.add(Component.translatable("station.removeDrive"));
            } else {
                text.add(Component.translatable("station.interactDrive"));
            }
        } else {
            text.add(Component.translatable("station.insertDrive"));
        }
        printGeneric(g, block, text);
    }

    private static void renderHTR3(GuiGraphics g, Level world, BlockPos pos, MachineHTR3 block) {
        if (!CelestialBody.inOrbit(world)) return;
        if (!(world.getBlockEntity(pos) instanceof TileEntityMachineHTR3 thruster)) return;
        List<Component> text = new ArrayList<>();
        if (!thruster.isFacingPrograde()) {
            text.add(PropulsionUtil.blinkWarning("atmosphere.engineFacing"));
        } else {
            for (FluidTank tank : thruster.tanks) text.add(PropulsionUtil.tankLine(tank, true));
            if (block.lookedAtPort(pos, world.getBlockState(pos)) != null) {
                text.add(Component.literal("Connect to PWR from here"));
            }
        }
        printGeneric(g, block, text);
    }

    private static void renderHTRF4(GuiGraphics g, Level world, BlockPos pos, MachineHTRF4 block) {
        if (!CelestialBody.inOrbit(world)) return;
        if (!(world.getBlockEntity(pos) instanceof TileEntityMachineHTRF4 thruster)) return;
        List<Component> text = new ArrayList<>();
        if (!thruster.isFacingPrograde()) {
            text.add(PropulsionUtil.blinkWarning("atmosphere.engineFacing"));
        } else {
            text.add(PropulsionUtil.powerLine(thruster.getEnergyStored()));
            for (FluidTank tank : thruster.tanks) text.add(PropulsionUtil.tankLine(tank, true));
            BlockPos port = block.lookedAtPort(pos, world.getBlockState(pos));
            if (port != null) {
                if (pos.getX() == port.getX() || pos.getZ() == port.getZ()) {
                    text.add(Component.literal("Connect to Plasma Heater from here"));
                } else {
                    text.add(Component.literal("Connect to power from here"));
                }
            }
        }
        printGeneric(g, block, text);
    }

    private static void renderHTRNeo(GuiGraphics g, Level world, BlockPos pos, MachineHTRFNeo block) {
        if (!CelestialBody.inOrbit(world)) return;
        if (!(world.getBlockEntity(pos) instanceof TileEntityMachineHTRNeo thruster)) return;
        List<Component> text = new ArrayList<>();
        if (!thruster.isFacingPrograde()) {
            text.add(PropulsionUtil.blinkWarning("atmosphere.engineFacing"));
        } else {
            text.add(Component.literal("Plasma Energy: ").append(Component.literal(BobMathUtil.getShortNumber(thruster.plasmaEnergy) + "TU")
                    .withStyle(thruster.plasmaEnergy == 0 ? ChatFormatting.RED : ChatFormatting.GREEN)));
            text.add(Component.literal("Power: ").append(Component.literal(BobMathUtil.getShortNumber(thruster.getEnergyStored()) + "HE")
                    .withStyle(thruster.getEnergyStored() < TileEntityMachineHTRNeo.maxPower ? ChatFormatting.RED : ChatFormatting.GREEN)));
            int heat = (int) Math.ceil(thruster.getTemperature());
            text.add(Component.literal("Temperature: ").append(Component.literal(heat + "K")
                    .withStyle(heat > 123 ? ChatFormatting.RED : ChatFormatting.AQUA)));
            text.add(PropulsionUtil.tankLine(thruster.getCoolantTanks()[0], true));
            text.add(PropulsionUtil.tankLine(thruster.getCoolantTanks()[1], false));
            if (!thruster.isCool()) text.add(PropulsionUtil.blinkLiteral("INSUFFICIENT COOLING"));
            BlockPos port = block.lookedAtPort(pos, world.getBlockState(pos));
            if (port != null) {
                if (pos.getX() == port.getX() || pos.getZ() == port.getZ()) {
                    text.add(Component.literal("Connect to Fusion Reactor from here"));
                }
            }
        }
        printGeneric(g, block, text);
    }

    private static void renderXenonThruster(GuiGraphics g, Level world, BlockPos pos, MachineXenonThruster block) {
        if (!CelestialBody.inOrbit(world)) return;
        if (!(world.getBlockEntity(pos) instanceof TileEntityXenonThruster thruster)) return;
        List<Component> text = new ArrayList<>();
        if (!thruster.isFacingPrograde()) {
            text.add(PropulsionUtil.blinkWarning("atmosphere.engineFacing"));
        } else {
            text.add(PropulsionUtil.powerLine(thruster.getEnergyStored()));
            for (FluidTank tank : thruster.tanks) text.add(PropulsionUtil.tankLine(tank, true));
        }
        printGeneric(g, block, text);
    }

    private static void renderLaunchPad(GuiGraphics g, Level world, BlockPos pos, LaunchPadRocket block) {
        if (CelestialBody.inOrbit(world)) {
            List<Component> text = new ArrayList<>();
            text.add(Component.literal("! ! ! ").append(Component.translatable("atmosphere.yesOrbit")).append(" ! ! !")
                    .withStyle(s -> s.withColor(BobMathUtil.getBlink() ? 0xff0000 : 0xffff00)));
            printGeneric(g, block, text);
            return;
        }
        if (!(world.getBlockEntity(pos) instanceof TileEntityLaunchPadRocket pad)) return;
        if (pad.rocket == null) return;
        List<Component> text = new ArrayList<>();
        text.add(Component.literal("Required fuels:"));
        for (FluidTank tank : pad.tanks) {
            if (tank.getTankType() == ModFluids.NONE.getSource()) continue;
            text.add(Component.literal("-> ").withStyle(ChatFormatting.GREEN)
                    .append(FluidType.forFluid(tank.getTankType()).getLocalizedName().copy().withStyle(ChatFormatting.RESET))
                    .append(Component.literal(": " + tank.getFill() + "/" + tank.getMaxFill() + "mB").withStyle(ChatFormatting.RESET)));
        }
        if (pad.solidFuel.max > 0) {
            text.add(Component.literal("-> ").withStyle(ChatFormatting.GREEN)
                    .append(Component.translatable(ModItems.ROCKET_FUEL.get().getDescriptionId()).withStyle(ChatFormatting.RESET))
                    .append(Component.literal(": " + pad.solidFuel.level + "/" + pad.solidFuel.max + "kg").withStyle(ChatFormatting.RESET)));
        }
        if (text.size() <= 1) return;
        printGeneric(g, block, text);
    }
}
