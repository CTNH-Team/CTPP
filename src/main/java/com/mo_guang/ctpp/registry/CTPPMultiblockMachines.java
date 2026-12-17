package com.mo_guang.ctpp.registry;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.machine.property.GTMachineModelProperties;
import com.gregtechceu.gtceu.api.machine.trait.WorkLogic;
import com.gregtechceu.gtceu.api.pattern.FactoryBlockPattern;
import com.gregtechceu.gtceu.api.pattern.MultiblockShapeInfo;
import com.gregtechceu.gtceu.api.pattern.Predicates;
import com.gregtechceu.gtceu.api.pattern.util.RelativeDirection;
import com.gregtechceu.gtceu.common.data.GCYMBlocks;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.common.data.models.GTMachineModels;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import com.ctnhlang.CN;
import com.ctnhlang.EN;
import com.mo_guang.ctpp.CTPP;
import com.mo_guang.ctpp.CTPPRegistration;
import com.mo_guang.ctpp.api.CTPPPartAbility;
import com.mo_guang.ctpp.api.CTPPPredicates;
import com.mo_guang.ctpp.api.pattern.FactoryStaticBlockPattern;
import com.mo_guang.ctpp.client.render.OreWashingPoolFluidRender;
import com.mo_guang.ctpp.common.machine.multiblock.*;
import com.mo_guang.ctpp.common.machine.multiblock.windmillController.WindMillControlMachine;
import com.mo_guang.ctpp.util.CommonTooltips;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.Create;
import tech.vixhentx.mcmod.ctnhlib.langprovider.Lang;

import java.util.Comparator;

import static com.gregtechceu.gtceu.api.pattern.Predicates.blocks;
import static com.gregtechceu.gtceu.common.data.GTBlocks.*;
import static com.gregtechceu.gtceu.common.data.GTMaterialBlocks.CABLE_BLOCKS;
import static com.gregtechceu.gtceu.common.data.GTMaterialBlocks.MATERIAL_BLOCKS;
import static com.gregtechceu.gtceu.common.data.GTMaterials.TreatedWood;
import static com.mo_guang.ctpp.CTPPRegistration.REGISTRATE;
import static com.mo_guang.ctpp.config.ConfigUtils.ctnhEnabled;
import static net.minecraft.world.level.block.Blocks.*;

public class CTPPMultiblockMachines {

    @CN({ "能量守恒", "应力转化EU的基础效率为128：1", "需要至少512su以启动机器",
            "线圈等级每升高一级，总效率提高§a10%§r（初始为90%）", "同时更高级的磁铁意味着更高的能量转化效率",
            "发电上限受到机械等级的影响，机械等级每升高一级，发电上限提高§a4倍§r",
            "§c动力仓等级达到HV及以上时，最高等级的动力仓每高于MV一级，总效率减少10个百分点（最低10%）§r" })
    @EN({ "Energy Conversation", "The base conversion efficiency from stress to EU is 128:1",
            "Requires at least 512 SU to activate the machine",
            "Each level of coil tier improves total efficiency by §a10%§r (initial value: 90%)",
            "At the same time, higher-tier magnets mean higher energy conversion efficiency",
            "The generation limit is affected by the mechanical tier, and each level of mechanical tier increases the generation limit by §a4 times§r",
            "§cIf any kinetic input hatch is HV or above, the highest-tier hatch subtracts 10 percentage points of total efficiency for each tier above MV (minimum 10%)§r" })
    static Lang[] kineticGeneratorTooltip;

    @CN({ "一个输出应力的机器", "转子支架每升高一级,涡轮效率增加§610%§r",
            "蒸汽类型的机器在电压等级高于§6HV§r时,每一级发电效率会减少10%",
            "运行效率会获得1 + (机械等级/(机械等级 + 1))的效率加成" })
    @EN({ "A machine that can output kinetic",
            "Each level of the rotor holder upgrade increases turbine efficiency by §610%§r",
            "Steam-type machines lose 10% efficiency for each voltage tier above §6HV§r",
            "Running efficiency will gain an addition of (1 + tier/(tier + 1))" })
    static Lang[] kineticSteamTurbineTooltip;

    @CN({ "风力总控！越多越强！",
            "-会检测多方块周围半径32格内的风车轴承\n-总输出的应力为：周围的风车轴承数x(周围风车总应力输出 + 512)\n-§4最多控制(4 + 4 * 机械等级)个风车！§r",
            "64格范围内存在其他风车控制中心会使得输出变为0" })
    @EN({ "Windmill Master Control! The more, the stronger!",
            "-Detects windmill bearings within a radius of 32 blocks around the multiblock. \n-The total stress output is calculated as: Number of windmill bearings × (Total stress output of surrounding windmills + 512). \n-§4Can control up to (4 + 4 * tier) windmills!§r",
            "If there are other windmill controllers within 64 blocks, the output will decrease to 0." })
    static Lang[] windmillControlCenterTooltip;

    @CN({ "艺术就是爆炸！", "大型聚爆应力厂使用爆炸物以及一小部分电力运行，以此产生大量应力",
            "持续运行时会逐渐减少电力消耗，最低可为0", "§a应力飞升之路§r" })
    @EN({ "Art is an explosion!",
            "The Explosive Vortex Stress Induction System (EVSIS) using explosives and a small amount of electricity to generate massive stress.",
            "Electricity consumption gradually decreases during continuous operation, with a minimum of 0.",
            "§aThe Path to Stress Ascension§r" })
    static Lang[] boomOfCreateTooltip;

    @CN({
            "大型应力水洗矿池，仅处理含副产的水洗/蒸馏水洗矿配方（无副产水洗由鼓风机水洗处理）",
            "-水池容量 §b16,000 mB§r：每 §b1,000 mB§r 水提供 1 并行，最多 §a16 跨配方并行§r",
            "-最低 §e16 RPM§r（§e2,048 SU§r），每提高 1 RPM 需增加 §e128 SU§r；单次洗矿时间仅由转速、洁净度与水质决定（与矿石数量无关）",
            "-洗矿不消耗水但会降低§b洁净度§r；洁净度越高，洗矿速度与§6副产概率§r越高（蒸馏水更快且副产更高）",
            "-注水与排水仅在洗矿周期之间进行；§c若持续注水或排水，将阻止机器开始洗矿§r",
            "-仅在洁净度为 §a100%§r 时排出清水/蒸馏水，否则排出§6污水§r"
    })
    @EN({
            "Large kinetic ore washing basin for byproduct-bearing water/distilled-water ore washing (no-byproduct washing is handled by Create fan splashing)",
            "-Pool capacity §b16,000 mB§r: each §b1,000 mB§r grants 1 parallel, up to §a16 cross-recipe parallels§r",
            "-Requires §e2,048 SU§r at the minimum §e16 RPM§r, plus §e128 SU§r per additional RPM; cycle duration depends only on RPM, cleanliness, and water type (independent of ore count)",
            "-Washing consumes no water but reduces §bcleanliness§r; higher cleanliness boosts speed and §6byproduct chance§r (Distilled Water is faster with higher byproduct bonus)",
            "-Water fill and drain occur only between cycles; §ccontinuous filling or draining prevents washing from starting§r",
            "-Drains clean Water/Distilled Water only at §a100%§r cleanliness; otherwise drains §6Sewage§r"
    })
    static Lang[] oreWashingPoolTooltip;

    public static void init() {}

    private static Comparator<IMultiPart> kineticOutputPartSorter(MultiblockControllerMachine machine) {
        return Comparator
                .comparing((IMultiPart part) -> part.self().getPos(),
                        RelativeDirection.RIGHT.getSorter(machine.getFrontFacing(), machine.getUpwardsFacing(),
                                machine.isFlipped()))
                .thenComparing(part -> part.self().getPos(),
                        RelativeDirection.DOWN.getSorter(machine.getFrontFacing(), machine.getUpwardsFacing(),
                                machine.isFlipped()))
                .thenComparing(part -> part.self().getPos(),
                        RelativeDirection.FRONT.getSorter(machine.getFrontFacing(), machine.getUpwardsFacing(),
                                machine.isFlipped()));
    }

    public static MultiblockMachineDefinition SMASHING_FACTORY = CTPPRegistration.conditionalRegistration(
            ctnhEnabled("SmashingFactory"),
            () -> REGISTRATE.multiblock("smashing_factory", KineticWorkableMultiblockMachine::new)
                    .cnLangValue("粉碎工厂")
                    .rotationState(RotationState.NON_Y_AXIS)
                    .appearanceBlock(AllBlocks.ANDESITE_CASING)
                    .recipeType(CTPPRecipeTypes.SMASHING_FACTORY_RECIPES)
                    .tooltips(CommonTooltips.KINETIC_OVERCLOCK.translate(),
                            CommonTooltips.INPUT_SPEED.translate().withStyle(ChatFormatting.YELLOW))
                    .recipeModifier(CTPPRecipeModifiers.KINETIC_PARALLEL)
                    .pattern(definition -> FactoryBlockPattern.start()
                            .aisle("AAAAA", "ABBBA", "ABBBA")
                            .aisle("AAAAA", "A   A", "AC CA")
                            .aisle("AAAAA", "A   A", "AC CA")
                            .aisle("AAAAA", "A   A", "AC CA")
                            .aisle("AAAAA", "AB@BA", "ABBBA")
                            .where("A", blocks(AllBlocks.ANDESITE_CASING.get()))
                            .where("B", blocks(AllBlocks.ANDESITE_CASING.get())
                                    .or(Predicates.autoAbilities(definition.getRecipeTypes()))
                                    .or(Predicates.abilities(CTPPPartAbility.INPUT_KINETIC))
                                    .or(Predicates.abilities(CTPPPartAbility.MECHANICAL_UPGRADE)
                                            .setExactLimit(1)))
                            .where("C", blocks(AllBlocks.CRUSHING_WHEEL.get()))
                            .where("@", Predicates.controller(blocks(definition.getBlock())))
                            .where(" ", Predicates.any())
                            .build())
                    .shapeInfo(definition -> MultiblockShapeInfo.builder()
                            .aisle("AAAAA", "AE@FA", "AAGAA")
                            .aisle("AAAAA", "A   A", "AC CA")
                            .aisle("AAAAA", "A   A", "AC CA")
                            .aisle("AAAAA", "A   A", "AC CA")
                            .aisle("AAAAA", "AADAA", "AAAAA")
                            .where('A', AllBlocks.ANDESITE_CASING.get())
                            .where('C',
                                    AllBlocks.CRUSHING_WHEEL.get().defaultBlockState()
                                            .setValue(BlockStateProperties.AXIS, Direction.Axis.Z))
                            .where('D', CTPPMachines.KINETIC_INPUT_BOX[GTValues.LV], Direction.SOUTH)
                            .where('E', GTMachines.ITEM_IMPORT_BUS[GTValues.LV], Direction.NORTH)
                            .where('F', GTMachines.ITEM_EXPORT_BUS[GTValues.LV], Direction.NORTH)
                            .where('G', CTPPMachines.MECHANICAL_UPGRADE_BUS[GTValues.LV], Direction.NORTH)
                            .where('@', CTPPMultiblockMachines.SMASHING_FACTORY, Direction.NORTH)
                            .build())
                    .workableCasingModel(CTPP.id("block/create/andesite_casing"),
                            GTCEu.id("block/multiblock/large_chemical_reactor"))
                    .register());
    public static MultiblockMachineDefinition KINETIC_GENERATOR = CTPPRegistration.conditionalRegistration(
            ctnhEnabled("KineticGenerator"),
            () -> REGISTRATE.multiblock("kinetic_generator", KineticGeneratorMachine::new)
                    .cnLangValue("应力发电机")
                    .rotationState(RotationState.NON_Y_AXIS)
                    .allowExtendedFacing(false)
                    .recipeType(CTPPRecipeTypes.KINETIC_GENERATOR_RECIPES)
                    .appearanceBlock(CASING_STEEL_SOLID)
                    .generator(true)
                    .recipeModifier(KineticGeneratorMachine::recipeModifier, true)
                    .tooltips(
                            kineticGeneratorTooltip[0].translate().withStyle(ChatFormatting.GRAY),
                            kineticGeneratorTooltip[1].translate(),
                            kineticGeneratorTooltip[2].translate(),
                            kineticGeneratorTooltip[3].translate(),
                            kineticGeneratorTooltip[4].translate(),
                            kineticGeneratorTooltip[6].translate(),
                            CommonTooltips.INPUT_SPEED.translate())
                    .pattern(definition -> FactoryStaticBlockPattern.start()
                            .aisle("DDDDDDD", "##MMMG#", "##MMMG#", "##MMMG#", "#######")
                            .aisle("FFMMMGF", "ECTTTGK", "ECTTTGK", "ECTTTGK", "##MMMG#")
                            .aisle("FFMMMGF", "ECTTTGK", "EBBBBGK", "ECTTTGK", "##MMMG#")
                            .aisle("FFMMMGF", "ECTTTGK", "E@TTTGK", "ECTTTGK", "##MMMG#")
                            .aisle("DDDDDDD", "##MMMG#", "##MMMG#", "##MMMG#", "#######")
                            .where("G", Predicates.blocks(CASING_STEEL_SOLID.get()), false)
                            .where("M", CTPPPredicates.magnetBlock(), false)
                            .where("B",
                                    Predicates.blocks(CABLE_BLOCKS.get(TagPrefix.wireGtHex, GTMaterials.Copper).get()))
                            .where("F",
                                    Predicates.blocks(MATERIAL_BLOCKS.get(TagPrefix.frameGt, GTMaterials.Steel).get()))
                            .where("D", Predicates.blocks(STEEL_HULL.get()))
                            .where("C", Predicates.blocks(CASING_STEEL_SOLID.get())
                                    .or(Predicates.abilities(PartAbility.MAINTENANCE).setExactLimit(1))
                                    .or(Predicates.abilities(PartAbility.IMPORT_FLUIDS).setExactLimit(1))
                                    .or(Predicates.abilities(CTPPPartAbility.MECHANICAL_UPGRADE)
                                            .setExactLimit(1)))
                            .where("K", Predicates.blocks(CASING_STEEL_SOLID.get())
                                    .or(Predicates.abilities(CTPPPartAbility.INPUT_KINETIC).setMinGlobalLimited(1)))
                            .where("E", Predicates.blocks(CASING_STEEL_SOLID.get())
                                    .or(Predicates.abilities(PartAbility.OUTPUT_ENERGY).setMinGlobalLimited(1)))
                            .where("T", Predicates.heatingCoils())
                            .where("#", Predicates.any())
                            .where("@", Predicates.controller(Predicates.blocks(definition.get())))
                            .build())
                    .workableCasingModel(GTCEu.id("block/casings/solid/machine_casing_solid_steel"),
                            GTCEu.id("block/multiblock/generator/large_steam_turbine"))
                    .register());
    public static MultiblockMachineDefinition KINETIC_STEAM_TURBINE = CTPPRegistration.conditionalRegistration(
            ctnhEnabled("KineticSteamTurbine"),
            () -> REGISTRATE.multiblock("kinetic_steam_turbine", KineticTurbineMachine::new)
                    .cnLangValue("机械蒸汽涡轮")
                    .rotationState(RotationState.NON_Y_AXIS)
                    .partSorter(CTPPMultiblockMachines::kineticOutputPartSorter)
                    .recipeType(CTPPRecipeTypes.KINETIC_STEAM_TURBINE_RECIPES)
                    .alwaysTryModifyRecipe(true)
                    .appearanceBlock(CASING_BRONZE_BRICKS)
                    .tooltips(kineticSteamTurbineTooltip[0].translate(),
                            kineticSteamTurbineTooltip[1].translate(),
                            kineticSteamTurbineTooltip[2].translate().withStyle(ChatFormatting.RED),
                            kineticSteamTurbineTooltip[3].translate(),
                            CommonTooltips.MECHANICAL_TIER_MACHINE.translate())
                    .recipeModifiers(KineticTurbineMachine::recipeModifier)
                    .pattern(definition -> FactoryBlockPattern.start()
                            .aisle("AAAAAAAA", "BBBBCC##", "BBBBBB##", "BBBB####", "########")
                            .aisle("BBBBAAAA", " B##BBCC", " B####BF", " B##BB##", "BBBB####")
                            .aisle("BBBBBBAA", " B####BF", " DEEEEEF", " B####BF", "BBBBBB##")
                            .aisle("BBBBAAAA", " B##BBCC", " B####BF", " B##BB##", "BBBB####")
                            .aisle("AAAAAAAA", "BBBB@C##", "BBBBBB##", "BBBB####", "########")
                            .where("B", Predicates.blocks(GTBlocks.CASING_BRONZE_BRICKS.get()))
                            .where("E", Predicates.blocks(CASING_BRONZE_GEARBOX.get()))
                            .where("A", Predicates.blocks(BRONZE_BRICKS_HULL.get()))
                            .where("F", Predicates.blocks(GTBlocks.CASING_BRONZE_BRICKS.get())
                                    .or(Predicates.abilities(CTPPPartAbility.OUTPUT_KINETIC).setMinGlobalLimited(1)))
                            .where("C", Predicates.blocks(GTBlocks.CASING_BRONZE_BRICKS.get())
                                    .or(Predicates.autoAbilities(definition.getRecipeTypes()))
                                    .or(Predicates.abilities(PartAbility.MAINTENANCE).setExactLimit(1))
                                    .or(Predicates.abilities(PartAbility.MUFFLER).setExactLimit(1))
                                    .or(Predicates.abilities(CTPPPartAbility.MECHANICAL_UPGRADE)
                                            .setExactLimit(1)))
                            .where("D", Predicates.abilities(PartAbility.ROTOR_HOLDER).setExactLimit(1))
                            .where("#", Predicates.any())
                            .where("@", Predicates.controller(Predicates.blocks(definition.get())))
                            .build())
                    .workableCasingModel(GTCEu.id("block/casings/solid/machine_casing_bronze_plated_bricks"),
                            GTCEu.id("block/multiblock/generator/large_steam_turbine"))
                    .register());
    public static MultiblockMachineDefinition SEAWEED_FARM = CTPPRegistration.conditionalRegistration(
            ctnhEnabled("SeaweedFarm"),
            () -> REGISTRATE.multiblock("seaweed_farm", KineticWorkableMultiblockMachine::new)
                    .cnLangValue("海草养殖农场")
                    .rotationState(RotationState.NON_Y_AXIS)
                    .recipeType(CTPPRecipeTypes.SEAWEED_FARM)
                    .recipeModifier(CTPPRecipeModifiers.KINETIC_PARALLEL)
                    .tooltips(CommonTooltips.KINETIC_OVERCLOCK.translate())
                    .appearanceBlock(AllBlocks.ANDESITE_CASING)
                    .pattern(definition -> FactoryBlockPattern.start()
                            .aisle("CNNNNNC", "CGGGGGC", "CGGGGGC", "CGGGGGC", "CNNNNNC")
                            .aisle("DSSSSSD", "G#####G", "G#####G", "GFFFFFG", "DBBBBBD")
                            .aisle("DSSSSSD", "G#####G", "G#####G", "GLLLLLG", "EBBBBBE")
                            .aisle("DSSSSSD", "G#####G", "G#####G", "GFFFFFG", "DBBBBBD")
                            .aisle("CNNKNNC", "CGGGGGC", "CGGGGGC", "CGGGGGC", "CNNNNNC")
                            .where("C", Predicates.blocks(AllBlocks.ANDESITE_CASING.get()))
                            .where("N", Predicates.blocks(AllBlocks.ANDESITE_CASING.get())
                                    .or(Predicates.autoAbilities(definition.getRecipeTypes()))
                                    .or(Predicates.abilities(PartAbility.MAINTENANCE).setExactLimit(1))
                                    .or(Predicates.abilities(CTPPPartAbility.MECHANICAL_UPGRADE)
                                            .setMaxGlobalLimited(1)))
                            .where("K", Predicates.controller(Predicates.blocks(definition.get())))
                            .where("D", Predicates.blocks(AllBlocks.ANDESITE_CASING.get()))
                            .where("E", Predicates.abilities(CTPPPartAbility.INPUT_KINETIC).setExactLimit(1)
                                    .or(Predicates.blocks(AllBlocks.ANDESITE_CASING.get())))
                            .where("F", Predicates.blocks(AllBlocks.MECHANICAL_HARVESTER.get()))
                            .where("L", Predicates.blocks(AllBlocks.ANDESITE_CASING.get()))
                            .where("B", Predicates.blocks(Blocks.OAK_PLANKS))
                            .where("S", Predicates.blocks(Blocks.SAND))
                            .where("G", Predicates.blocks(GTBlocks.CASING_TEMPERED_GLASS.get()))
                            .where("#", Predicates.blocks(Blocks.WATER))
                            .build())
                    .workableCasingModel(CTPP.id("block/create/andesite_casing"),
                            GTCEu.id("block/multiblock/coke_oven"))
                    .register());
    public static MultiblockMachineDefinition WINDMILL_CONTROL_CENTER = CTPPRegistration.conditionalRegistration(
            ctnhEnabled("WindmillControlCenter"),
            () -> REGISTRATE.multiblock("windmill_control_center", WindMillControlMachine::new)
                    .cnLangValue("风车控制中心")
                    .rotationState(RotationState.NON_Y_AXIS)
                    .allowExtendedFacing(false)
                    .partSorter(CTPPMultiblockMachines::kineticOutputPartSorter)
                    .recipeType(CTPPRecipeTypes.WINDMILL_CONTROL)
                    .appearanceBlock(AllBlocks.BRASS_CASING)
                    .recipeModifiers(WindMillControlMachine::recipeModifier)
                    .tooltips(
                            windmillControlCenterTooltip[0].translate().withStyle(ChatFormatting.GRAY),
                            windmillControlCenterTooltip[1].translate(),
                            CommonTooltips.MECHANICAL_TIER_MACHINE.translate(),
                            windmillControlCenterTooltip[2].translate().withStyle(ChatFormatting.RED))
                    .pattern(definition -> FactoryStaticBlockPattern.start()
                            .aisle("AABPPPPPBAA", "###CDDDC###", "###CDDDC###", "###CDDDC###", "AAACCCCCAAA",
                                    "###########", "#####EE####", "####EE#####", "####E######", "###########",
                                    "###########", "######E####", "#####EE####", "####EE#####", "####E######",
                                    "###########", "###########", "######E####", "#####EE####", "####EE#####",
                                    "####E######", "###########", "###########", "######E####", "#####EE####",
                                    "###EEE#####")
                            .aisle("AFFCCCCCFFA", "#GFF###FFG#", "#HFF###FFH#", "#GFF###FFG#", "AFFCCICCFFA",
                                    "#####J#####", "#####KE####", "###########", "###E#######", "###E#######",
                                    "#######E###", "#######E###", "###########", "###########", "###E#######",
                                    "###E#######", "#######E###", "#######E###", "###########", "###########",
                                    "###E#######", "###E#######", "#######E###", "#######E###", "###########",
                                    "###########")
                            .aisle("BFCCCCCCCFB", "#F#######F#", "#F#######F#", "#F#######F#", "AFCCCICCCFA",
                                    "#####J#####", "####KKE####", "###########", "###########", "##E#####E##",
                                    "##E#####E##", "###########", "###########", "###########", "###########",
                                    "##E#####E##", "##E#####E##", "###########", "###########", "###########",
                                    "###########", "##E#####E##", "##E#####E##", "###########", "###########",
                                    "###########")
                            .aisle("PCCCCCCCCCP", "CF#######FC", "CF#######FC", "CF#######FC", "CCCCCICCCCC",
                                    "#####J#####", "####KE#####", "###########", "#########E#", "#########E#",
                                    "#E#########", "#E#########", "###########", "###########", "#########E#",
                                    "#########E#", "#E#########", "#E#########", "###########", "###########",
                                    "#########E#", "#########E#", "#E#########", "#E#########", "###########",
                                    "##########E")
                            .aisle("PCCCLMLCCCP", "D#########D", "D#########D", "D#########D", "CCCCLMLCCCC",
                                    "####JJJ####", "EEE#KEKKK##", "##########E", "##########E", "###########",
                                    "###########", "E##########", "E##########", "##########E", "##########E",
                                    "###########", "###########", "E##########", "E##########", "##########E",
                                    "##########E", "###########", "###########", "E##########", "E##########",
                                    "##########E")
                            .aisle("PCCCMCMCCCP", "D####N####D", "D####N####D", "D####N####D", "CIIIMOMIIIC",
                                    "#JJJJJJJJJ#", "EKKEEEEEKKE", "E#########E", "###########", "###########",
                                    "###########", "###########", "E#########E", "E#########E", "###########",
                                    "###########", "###########", "###########", "E#########E", "E#########E",
                                    "###########", "###########", "###########", "###########", "E#########E",
                                    "E#########E")
                            .aisle("PCCCLMLCCCP", "D#########D", "D#########D", "D#########D", "CCCCLMLCCCC",
                                    "####JJJ####", "##KKKEK#EEE", "E##########", "E##########", "###########",
                                    "###########", "##########E", "##########E", "E##########", "E##########",
                                    "###########", "###########", "##########E", "##########E", "E##########",
                                    "E##########", "###########", "###########", "##########E", "##########E",
                                    "E##########")
                            .aisle("PCCCCCCCCCP", "CF#######FC", "CF#######FC", "CF#######FC", "CCCCCICCCCC",
                                    "#####J#####", "#####EK####", "###########", "#E#########", "#E#########",
                                    "#########E#", "#########E#", "###########", "###########", "#E#########",
                                    "#E#########", "#########E#", "#########E#", "###########", "###########",
                                    "#E#########", "#E#########", "#########E#", "#########E#", "###########",
                                    "E##########")
                            .aisle("BFCCCCCCCFB", "#F#######F#", "#F#######F#", "#F#######F#", "AFCCCICCCFA",
                                    "#####J#####", "####EKK####", "###########", "###########", "##E#####E##",
                                    "##E#####E##", "###########", "###########", "###########", "###########",
                                    "##E#####E##", "##E#####E##", "###########", "###########", "###########",
                                    "###########", "##E#####E##", "##E#####E##", "###########", "###########",
                                    "###########")
                            .aisle("AFFCCCCCFFA", "#GFF###FFG#", "#HFF###FFH#", "#GFF###FFG#", "AFFCCICCFFA",
                                    "#####J#####", "####EK#####", "###########", "#######E###", "#######E###",
                                    "###E#######", "###E#######", "###########", "###########", "#######E###",
                                    "#######E###", "###E#######", "###E#######", "###########", "###########",
                                    "#######E###", "#######E###", "###E#######", "###E#######", "###########",
                                    "###########")
                            .aisle("AABPP@PPBAA", "###PPPPP###", "###CDDDC###", "###CDDDC###", "AAACCCCCAAA",
                                    "###########", "####EE#####", "#####EE####", "######E####", "###########",
                                    "###########", "####E######", "####EE#####", "#####EE####", "######E####",
                                    "###########", "###########", "####E######", "####EE#####", "#####EE####",
                                    "######E####", "###########", "###########", "####E######", "####EE#####",
                                    "#####EEE###")
                            .where("E", Predicates.blocks(Blocks.YELLOW_WOOL), false)
                            .where("J", Predicates.blocks(AllBlocks.LINEAR_CHASSIS.get()), false)
                            .where("K", Predicates.blocks(Blocks.WHITE_WOOL), false)
                            .where("A", Predicates.blocks(CASING_BRONZE_BRICKS.get()))
                            .where("B", Predicates.blocks(BRONZE_BRICKS_HULL.get()))
                            .where("C", Predicates.blocks(AllBlocks.BRASS_CASING.get()))
                            .where("D", Predicates.blocks(CASING_TEMPERED_GLASS.get()))
                            .where("F", Predicates.blocks(AllBlocks.RAILWAY_CASING.get()))
                            .where("G", Predicates.blocks(AllBlocks.METAL_GIRDER.get()))
                            .where("H", Predicates.blocks(AllBlocks.METAL_GIRDER.get()))
                            .where("I", Predicates.blocks(AllBlocks.ROSE_QUARTZ_LAMP.get()))
                            .where("L", Predicates.blocks(CASING_BRONZE_GEARBOX.get()))
                            .where("M", Predicates.blocks(CASING_BRONZE_PIPE.get()))
                            .where("N", Predicates.blocks(GCYMBlocks.CASING_INDUSTRIAL_STEAM.get()))
                            .where("O", Predicates.blocks(AllBlocks.WINDMILL_BEARING.get()))
                            .where("P", Predicates.blocks(AllBlocks.BRASS_CASING.get())
                                    .or(Predicates.autoAbilities(definition.getRecipeTypes()))
                                    .or(Predicates.abilities(CTPPPartAbility.OUTPUT_KINETIC))
                                    .or(Predicates.abilities(CTPPPartAbility.MECHANICAL_UPGRADE)))
                            .where("#", Predicates.any())
                            .where("@", Predicates.controller(Predicates.blocks(definition.get())))
                            .build())
                    .workableCasingModel(CTPP.id("block/create/brass_casing"),
                            CTPP.id("block/multiblock/windmill_control_center"))
                    .register());
    public static MultiblockMachineDefinition BOOM_OF_CREATE = CTPPRegistration.conditionalRegistration(
            ctnhEnabled("BoomOfCreate"),
            () -> REGISTRATE.multiblock("boom_of_create", KineticOutputMachine::new)
                    .cnLangValue("大型聚爆应力厂")
                    .rotationState(RotationState.NON_Y_AXIS)
                    .partSorter(CTPPMultiblockMachines::kineticOutputPartSorter)
                    .recipeType(CTPPRecipeTypes.BOOM_OF_CREATE)
                    .appearanceBlock(CASING_STEEL_SOLID)
                    .noRecipeModifier()
                    .tooltips(
                            boomOfCreateTooltip[0].translate().withStyle(ChatFormatting.GRAY),
                            boomOfCreateTooltip[1].translate(),
                            boomOfCreateTooltip[2].translate(),
                            boomOfCreateTooltip[3].translate())
                    .pattern(definition -> FactoryBlockPattern.start()
                            .aisle("######AAA######",
                                    "######AAA######",
                                    "######AAA######",
                                    "######AAA######",
                                    "######AAA######",
                                    "######AAA######",
                                    "######AAA######",
                                    "######AAA######",
                                    "######AAA######")
                            .aisle("#AAA##AAA##AAA#",
                                    "#AAA##AAA##AAA#",
                                    "#AAA##AAA##AAA#",
                                    "#AAA##AAA##AAA#",
                                    "#AAA##AAA##AAA#",
                                    "#AAA##AAA##AAA#",
                                    "#AAA##AAA##AAA#",
                                    "#AAA##AAA##AAA#",
                                    "#AAA##AAA##AAA#")
                            .aisle("#AAA##AAA##AAA#",
                                    "#AAABBBBBBBAAA#",
                                    "#AAABBCCCBBAAA#",
                                    "#AAABBCCCBBAAA#",
                                    "#AAABBCCCBBAAA#",
                                    "#AAABBCCCBBAAA#",
                                    "#AAABBCCCBBAAA#",
                                    "#AAABBBBBBBAAA#",
                                    "#AAA##AAA##AAA#")
                            .aisle("#AAA#######AAA#",
                                    "#AABBBBBBBBBAA#",
                                    "#AABCCCCCCCBAA#",
                                    "#AABCC   CCBAA#",
                                    "#AABCC   CCBAA#",
                                    "#AABCC   CCBAA#",
                                    "#AABCCCCCCCBAA#",
                                    "#AABBBBBBBBBAA#",
                                    "#AAA#######AAA#")
                            .aisle("###############",
                                    "##BBBBBBBBBBB##",
                                    "##BCCCCCCCCCB##",
                                    "##BC       CB##",
                                    "##BC   D   CB##",
                                    "##BC       CB##",
                                    "##BCCCCCCCCCB##",
                                    "##BBBBBBBBBBB##",
                                    "###############")
                            .aisle("###############",
                                    "##BBBEEEEEBBB##",
                                    "##BCCEEEEECCB##",
                                    "##BC       CB##",
                                    "##BC   D   CB##",
                                    "##BC       CB##",
                                    "##BCCEEEEECCB##",
                                    "##BBBEEEEEBBB##",
                                    "###############")
                            .aisle("AAA#########AAA",
                                    "AABBBEGGGEBBBAA",
                                    "AACCCEDDDECCCAA",
                                    "AAC         CAA",
                                    "AAC    D    CAA",
                                    "AAC         CAA",
                                    "AACCCEDDDECCCAA",
                                    "AABBBEGGGEBBBAA",
                                    "AAA#########AAA")
                            .aisle("AAA#########AAA",
                                    "AABBBEGGGEBBBAA",
                                    "AACCCEDFDECCCAA",
                                    "AAC    F    CAA",
                                    "AAC DDDFDDD CAA",
                                    "AAC    F    CAA",
                                    "AACCCEDFDECCCAA",
                                    "AABBBEGGGEBBBAA",
                                    "AAA#########AAA")
                            .aisle("AAA#########AAA",
                                    "AABBBEGGGEBBBAA",
                                    "AACCCEDDDECCCAA",
                                    "AAC         CAA",
                                    "AAC    D    CAA",
                                    "AAC         CAA",
                                    "AACCCEDDDECCCAA",
                                    "AABBBEGGGEBBBAA",
                                    "AAA#########AAA")
                            .aisle("###############",
                                    "##BBBEEEEEBBB##",
                                    "##BCCEEEEECCB##",
                                    "##BC       CB##",
                                    "##BC   D   CB##",
                                    "##BC       CB##",
                                    "##BCCEEEEECCB##",
                                    "##BBBEEEEEBBB##",
                                    "###############")
                            .aisle("###############",
                                    "##BBBBBBBBBBB##",
                                    "##BCCCCCCCCCB##",
                                    "##BC       CB##",
                                    "##BC   D   CB##",
                                    "##BC       CB##",
                                    "##BCCCCCCCCCB##",
                                    "##BBBBBBBBBBB##",
                                    "###############")
                            .aisle("#AAA#######AAA#",
                                    "#AABBBBBBBBBAA#",
                                    "#AABCCCCCCCBAA#",
                                    "#AABCC   CCBAA#",
                                    "#AABCC   CCBAA#",
                                    "#AABCC   CCBAA#",
                                    "#AABCCCCCCCBAA#",
                                    "#AABBBBBBBBBAA#",
                                    "#AAA#######AAA#")
                            .aisle("#AAA##AAA##AAA#",
                                    "#AAABBBBBBBAAA#",
                                    "#AAABBCCCBBAAA#",
                                    "#AAABBCCCBBAAA#",
                                    "#AAABBCCCBBAAA#",
                                    "#AAABBCCCBBAAA#",
                                    "#AAABBCCCBBAAA#",
                                    "#AAABBBBBBBAAA#",
                                    "#AAA##AAA##AAA#")
                            .aisle("#AAA##AAA##AAA#",
                                    "#AAA##AAA##AAA#",
                                    "#AAA##AAA##AAA#",
                                    "#AAA##AAA##AAA#",
                                    "#AAA##AAA##AAA#",
                                    "#AAA##AAA##AAA#",
                                    "#AAA##AAA##AAA#",
                                    "#AAA##AAA##AAA#",
                                    "#AAA##AAA##AAA#")
                            .aisle("######AAA######",
                                    "######A@A######",
                                    "######AAA######",
                                    "######AAA######",
                                    "######AAA######",
                                    "######AAA######",
                                    "######AAA######",
                                    "######AAA######",
                                    "######AAA######")
                            .where("A", Predicates.blocks(CASING_STEEL_SOLID.get())
                                    .or(Predicates.autoAbilities(definition.getRecipeTypes()))
                                    .or(Predicates.abilities(PartAbility.MAINTENANCE)).setMinGlobalLimited(1)
                                    .or(Predicates.abilities(CTPPPartAbility.MECHANICAL_UPGRADE)
                                            .setMaxGlobalLimited(1)))
                            .where("#", Predicates.any())
                            .where("@", Predicates.controller(Predicates.blocks(definition.get())))
                            .where("B", Predicates.blocks(CASING_STAINLESS_CLEAN.get()))
                            .where("C", Predicates.blocks(CASING_TITANIUM_STABLE.get()))
                            .where("D", Predicates.blocks(CASING_TUNGSTENSTEEL_ROBUST.get()))
                            .where("E", Predicates.blocks(CASING_LAMINATED_GLASS.get()))
                            .where("F", Predicates.blocks(CASING_TUNGSTENSTEEL_GEARBOX.get()))
                            .where("G", Predicates.abilities(CTPPPartAbility.OUTPUT_KINETIC)
                                    .or(Predicates.blocks(CASING_TUNGSTENSTEEL_ROBUST.get())))
                            .build())
                    .workableCasingModel(GTCEu.id("block/casings/solid/machine_casing_solid_steel"),
                            GTCEu.id("block/multiblock/generator/large_steam_turbine"))
                    .register());
    public static final MultiblockMachineDefinition BIG_DAM = REGISTRATE.multiblock("big_dam",
            BigDamMachine::new)
            .cnLangValue("三峡大坝")
            .rotationState(RotationState.NON_Y_AXIS)
            .allowExtendedFacing(false)
            .partSorter(CTPPMultiblockMachines::kineticOutputPartSorter)
            .recipeType(CTPPRecipeTypes.BIG_DAM)
            .noRecipeModifier()
            .appearanceBlock(() -> AllBlocks.INDUSTRIAL_IRON_BLOCK.get())
            .pattern(definition -> FactoryStaticBlockPattern.start()
                    .aisle("###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "##A##A##A##A##A##A##A##A##A##A##A##A##A####",
                            "##B##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "##FFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFF####",
                            "DDEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEE####")
                    .aisle("BBB#####B#####B#####B#####B#####B#####B####",
                            "##B#####B#####B#####B#####B#####B#####B####",
                            "##B#####B#####B#####B#####B#####B#####B####",
                            "##BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB####",
                            "##BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB####",
                            "FFBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB####",
                            "##BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB####",
                            "##BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB####",
                            "##BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB####",
                            "##BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB####",
                            "##BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB####",
                            "##BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB####",
                            "##BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB####",
                            "##BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB####",
                            "##BFFFFFBFFFFFBFFFFFBFFFFFBFFFFFBFFFFFB####",
                            "##FGGGGGFGGGGGFGGGGGFGGGGGFGGGGGFGGGGGF####",
                            "FFE#####E#####E#####E#####E#####E#####E####")
                    .aisle("BBB##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "#DB##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "#DBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB####",
                            "#DBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB####",
                            "#DBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB####",
                            "DDB##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "#DB##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "#DB##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "#DB##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "#DB##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "#DB##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "#DB##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "#DB##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "#DB##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "#DB#####B#####B#####B#####B#####B#####B####",
                            "#DE#####E#####E#####E#####E#####E#####E####",
                            "DD#########################################")
                    .aisle("BBB##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "##BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB####",
                            "##BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB####",
                            "##BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB####",
                            "##B##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "FFB##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "##B##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "##H##A##H##A##H##A##H##A##H##A##H##A##H####",
                            "##H##A##H##A##H##A##H##A##H##A##H##A##H####",
                            "##A##A##A##A##A##A##A##A##A##A##A##A##A####",
                            "##A##A##A##A##A##A##A##A##A##A##A##A##A####",
                            "##A##A##A##A##A##A##A##A##A##A##A##A##A####",
                            "##A##A##A##A##A##A##A##A##A##A##A##A##A####",
                            "##A##A##A##A##A##A##A##A##A##A##A##A##A####",
                            "##EEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEE####",
                            "###########################################",
                            "###########################################")
                    .aisle("BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB####",
                            "##BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB####",
                            "##BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB####",
                            "##B##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "##B##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "FFB##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "##H#####H#####H#####H#####H#####H#####H####",
                            "##H#####H#####H#####H#####H#####H#####H####",
                            "##I#####I#####I#####I#####I#####I#####I####",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################")
                    .aisle("BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB####",
                            "##BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB####",
                            "##B##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "##B##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "##B##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "FFB#####B#####B#####B#####B#####B#####B####",
                            "##H#####H#####H#####H#####H#####H#####H####",
                            "###########################################",
                            "##I#####I#####I#####I#####I#####I#####I####",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################")
                    .aisle("BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB####",
                            "##BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB####",
                            "##B##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "##B##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "###########################################",
                            "FF#########################################",
                            "##I#####I#####I#####I#####I#####I#####I####",
                            "###########################################",
                            "##I#####I#####I#####I#####I#####I#####I####",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################")
                    .aisle("BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB####",
                            "##BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB####",
                            "##B##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "###########################################",
                            "###########################################",
                            "FF#########################################",
                            "##IJJJJJIJJJJJIJJJJJIJJJJJIJJJJJIJJJJJI####",
                            "###########################################",
                            "##IJJJJJIJJJJJIJJJJJIJJJJJIJJJJJIJJJJJI####",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################")
                    .aisle("BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB####",
                            "##BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB####",
                            "##B##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "###########################################",
                            "###JJJJJ#JJJJJ#JJJJJ#JJJJJ#JJJJJ#JJJJJ#####",
                            "FF#########################################",
                            "##IJJJJJIJJJJJIJJJJJIJJJJJIJJJJJIJJJJJI####",
                            "###JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#####",
                            "##IJJJJJIJJJJJIJJJJJIJJJJJIJJJJJIJJJJJI####",
                            "###########################################",
                            "###JJJJJ#JJJJJ#JJJJJ#JJJJJ#JJJJJ#JJJJJ#####",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################")
                    .aisle("BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB",
                            "##BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBD##D",
                            "##B##B##B##B##B##B##B##B##B##B##B##B##BD##D",
                            "###JJJJJ#JJJJJ#JJJJJ#JJJJJ#JJJJJ#JJJJJ#D##D",
                            "###JJJJJ#JJJJJ#JJJJJ#JJJJJ#JJJJJ#JJJJJ#DDDD",
                            "FF#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#####",
                            "##I#####I#####I#####I#####I#####I#####I####",
                            "####C#C###C#C###C#C###C#C###C#C###C#C######",
                            "##I#####I#####I#####I#####I#####I#####I####",
                            "###JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#####",
                            "###JJJJJ#JJJJJ#JJJJJ#JJJJJ#JJJJJ#JJJJJ#####",
                            "###JJJJJ#JJJJJ#JJJJJ#JJJJJ#JJJJJ#JJJJJ#####",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################")
                    .aisle("BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB",
                            "#DBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB####",
                            "#DB##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "#D#########################################",
                            "#D#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#FFFF",
                            "DD##C#C###C#C###C#C###C#C###C#C###C#C######",
                            "##I#####I#####I#####I#####I#####I#####I####",
                            "####C#C###C#C###C#C###C#C###C#C###C#C######",
                            "##I#####I#####I#####I#####I#####I#####I####",
                            "####C#C###C#C###C#C###C#C###C#C###C#C######",
                            "###JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#####",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################")
                    .aisle("BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB",
                            "##BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB####",
                            "##HJJJJJHJJJJJHJJJJJHJJJJJHJJJJJHJJJJJH####",
                            "###JJJJJ#JJJJJ#JJJJJ#JJJJJ#JJJJJ#JJJJJ#####",
                            "#######################################FDDF",
                            "FF#####################################I###",
                            "##H#CHC#H#CHC#H#CHC#H#CHC#H#CHC#H#CHC#HH###",
                            "##H#CHC#H#CHC#H#CHC#H#CHC#H#CHC#H#CHC#HH###",
                            "##H#CHC#H#CHC#H#CHC#H#CHC#H#CHC#H#CHC#HH###",
                            "###########################################",
                            "###########################################",
                            "###JJJJJ#JJJJJ#JJJJJ#JJJJJ#JJJJJ#JJJJJ#####",
                            "###JJJJJ#JJJJJ#JJJJJ#JJJJJ#JJJJJ#JJJJJ#####",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################")
                    .aisle("BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB",
                            "##B##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "##H#####H#####H#####H#####H#####H#####H####",
                            "##EJJ#JJEJJ#JJEJJ#JJEJJ#JJEJJ#JJEJJ#JJE####",
                            "##E#C#C#E#C#C#E#C#C#E#C#C#E#C#C#E#C#C#EFDDF",
                            "FFE#C#C#E#C#C#E#C#C#E#C#C#E#C#C#E#C#C#E####",
                            "##H#CHC#H#CHC#H#CHC#H#CHC#H#CHC#H#CHC#HH###",
                            "##KKKKKKKKKKKKKKKKKKKKKKKKKKKKKKKKKKKKKH###",
                            "##H#CHC#H#CHC#H#CHC#H#CHC#H#CHC#H#CHC#HH###",
                            "####C#C###C#C###C#C###C#C###C#C###C#C######",
                            "####C#C###C#C###C#C###C#C###C#C###C#C######",
                            "###JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#####",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################")
                    .aisle("BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB",
                            "##B##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "##HJJJJJHJJJJJHJJJJJHJJJJJHJJJJJHJJJJJH####",
                            "##EJJJJJEJJJJJEJJJJJEJJJJJEJJJJJEJJJJJE####",
                            "##E#####E#####E#####E#####E#####E#####EFDDF",
                            "FFE#####E#####E#####E#####E#####E#####EI###",
                            "##H#CHC#H#CHC#H#CHC#H#CHC#H#CHC#H#CHC#HH###",
                            "##H#CHC#H#CHC#H#CHC#H#CHC#H#CHC#H#CHC#HH###",
                            "##H#CHC#H#CHC#H#CHC#H#CHC#H#CHC#H#CHC#HH###",
                            "###########################################",
                            "###########################################",
                            "###JJJJJ#JJJJJ#JJJJJ#JJJJJ#JJJJJ#JJJJJ#####",
                            "###JJJJJ#JJJJJ#JJJJJ#JJJJJ#JJJJJ#JJJJJ#####",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################")
                    .aisle("BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB",
                            "#DB##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "#DH##B##H##B##H##B##H##B##H##B##H##B##H####",
                            "#D#########################################",
                            "#D#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#FFFF",
                            "DD##C#C###C#C###C#C###C#C###C#C###C#C######",
                            "##E#####E#####E#####E#####E#####E#####E####",
                            "##E#C#C#E#C#C#E#C#C#E#C#C#E#C#C#E#C#C#E####",
                            "##E#####E#####E#####E#####E#####E#####E####",
                            "####C#C###C#C###C#C###C#C###C#C###C#C######",
                            "###JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#####",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################")
                    .aisle("##BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB",
                            "##B##B##B##B##B##B##B##B##B##B##B##B##BD##D",
                            "##B##B##B##B##B##B##B##B##B##B##B##B##BD##D",
                            "###JJJJJ#JJJJJ#JJJJJ#JJJJJ#JJJJJ#JJJJJ#DDDD",
                            "###JJJJJ#JJJJJ#JJJJJ#JJJJJ#JJJJJ#JJJJJ#DDDD",
                            "##EJJ#JJEJJ#JJEJJ#JJEJJ#JJEJJ#JJEJJ#JJE####",
                            "##E#####E#####E#####E#####E#####E#####E####",
                            "##E#C#C#E#C#C#E#C#C#E#C#C#E#C#C#E#C#C#E####",
                            "###########################################",
                            "###JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#####",
                            "###JJJJJ#JJJJJ#JJJJJ#JJJJJ#JJJJJ#JJJJJ#####",
                            "###JJJJJ#JJJJJ#JJJJJ#JJJJJ#JJJJJ#JJJJJ#####",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################")
                    .aisle("##BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB",
                            "##B##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "##B##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "#######################################FFFF",
                            "##EJJJJJEJJJJJEJJJJJEJJJJJEJJJJJEJJJJJE####",
                            "##E#####E#####E#####E#####E#####E#####E####",
                            "##EJJJJJEJJJJJEJJ#JJEJJJJJEJJJJJEJJJJJE####",
                            "###JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#####",
                            "###JJJJJ#JJJJJ#JJJJJ#JJJJJ#JJJJJ#JJJJJ#####",
                            "###########################################",
                            "###JJJJJ#JJJJJ#JJJJJ#JJJJJ#JJJJJ#JJJJJ#####",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################")
                    .aisle("##BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB",
                            "##B##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "##H##B##H##B##H##B##H##B##H##B##H##B##H####",
                            "##E#####E#####E#####E#####E#####E#####EFDDF",
                            "##E#####E#####E#####E#####E#####E#####E####",
                            "##E#####E#####E#####E#####E#####E#####E####",
                            "###JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#####",
                            "###########################################",
                            "###JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#JJ#####",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################")
                    .aisle("##BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB",
                            "##B##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "##H##B##H##B##H##B##H##B##H##B##H##B##H####",
                            "##H#####H#####H#####H#####H#####H#####HFDDF",
                            "##E#####E#####E#####E#####E#####E#####E####",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################")
                    .aisle("##BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB",
                            "##B##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "##B##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "##H#####H#####H#####H#####H#####H#####HFDDF",
                            "##H#####H#####H#####H#####H#####H#####H####",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################")
                    .aisle("##BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB",
                            "##BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB####",
                            "##B##B##B##B##B##B##B##B##B##B##B##B##B####",
                            "##B##B##B##B##B##B##B##B##B##B##B##B##BFFFF",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################")
                    .aisle("##BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB",
                            "##BBBBBBBBBBBBBBBBBB@BBBBBBBBBBBBBBBBBBD##D",
                            "##BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBD##D",
                            "##B##B##B##B##B##B##B##B##B##B##B##B##BDDDD",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################",
                            "###########################################")
                    .where("J", Predicates.blocks(TREATED_WOOD_PLANK.get()), false)
                    .where("C", Predicates.blocks(TREATED_WOOD_PLANK.get()), false)
                    .where("K",
                            Predicates.blocks(ChemicalHelper.getBlock(TagPrefix.block, CreateMaterials.AndesiteAlloy)),
                            false)
                    .where("D", Predicates.frames(TreatedWood))
                    .where("F", Predicates.blocks(TREATED_WOOD_PLANK.get()))
                    .where("G", Predicates.blocks(WATER))
                    .where("I", Predicates.blocks(AllBlocks.METAL_GIRDER.get()))
                    .where("E", Predicates.blocks(AllBlocks.ANDESITE_CASING.get()))
                    .where("A", Predicates.blocks(STONE_BRICK_WALL))
                    .where("B", Predicates.blocks(STONE_BRICKS)
                            .or(Predicates.autoAbilities(definition.getRecipeTypes()))
                            .or(Predicates.abilities(CTPPPartAbility.OUTPUT_KINETIC)).setMinGlobalLimited(1))
                    .where("H", Predicates.blocks(AllBlocks.INDUSTRIAL_IRON_BLOCK.get()))
                    .where("#", Predicates.any())
                    .where("@", Predicates.controller(Predicates.blocks(definition.get())))
                    .build())
            .workableCasingModel(ResourceLocation.tryParse("minecraft:block/stone_bricks"),
                    GTCEu.id("block/multiblock/implosion_compressor"))
            .register();
    public static final MultiblockMachineDefinition ORE_WASHING_POOL = CTPPRegistration.conditionalRegistration(
            ctnhEnabled("OreWashingPool"),
            () -> REGISTRATE.multiblock("ore_washing_pool", OreWashingPoolMachine::new)
                    .cnLangValue("机械洗矿池")
                    .langValue("Ore Washing Pool")
                    .rotationState(RotationState.NON_Y_AXIS)
                    .allowExtendedFacing(false)
                    .recipeType(GTRecipeTypes.ORE_WASHER_RECIPES)
                    .noRecipeModifier()
                    .appearanceBlock(AllBlocks.COPPER_CASING)
                    .tooltips(
                            oreWashingPoolTooltip[0].translate().withStyle(ChatFormatting.GRAY),
                            oreWashingPoolTooltip[1].translate(),
                            oreWashingPoolTooltip[2].translate(),
                            oreWashingPoolTooltip[3].translate(),
                            oreWashingPoolTooltip[4].translate(),
                            oreWashingPoolTooltip[5].translate(),
                            CommonTooltips.INPUT_SPEED.translate().withStyle(ChatFormatting.YELLOW))
                    .pattern(definition -> FactoryBlockPattern.start()
                            .aisle("CBBBBBC", "CGGGGGC", "CGGGGGC")
                            .aisle("BSSSSSB", "G     G", "G     G")
                            .aisle("BSSSSSB", "G     G", "G     G")
                            .aisle("BSSSSSB", "G     G", "G     G")
                            .aisle("BSSSSSB", "G     G", "G     G")
                            .aisle("BSSSSSB", "G     G", "G     G")
                            .aisle("CBBBBBC", "CBB@BBC", "CGGGGGC")
                            .where('C', Predicates.blocks(AllBlocks.COPPER_CASING.get()))
                            .where('S', Predicates.blocks(CTPPBlocks.STEEL_CASING.get()))
                            .where('G', Predicates.blocks(GTBlocks.CASING_TEMPERED_GLASS.get()))
                            .where('B', Predicates.blocks(AllBlocks.COPPER_CASING.get()).setMinGlobalLimited(12)
                                    .or(Predicates.abilities(PartAbility.IMPORT_ITEMS)
                                            .setMinGlobalLimited(1).setMaxGlobalLimited(4))
                                    .or(Predicates.abilities(PartAbility.EXPORT_ITEMS)
                                            .setMinGlobalLimited(1).setMaxGlobalLimited(4))
                                    .or(Predicates.abilities(PartAbility.IMPORT_FLUIDS)
                                            .setMinGlobalLimited(1).setMaxGlobalLimited(4))
                                    .or(Predicates.abilities(PartAbility.EXPORT_FLUIDS)
                                            .setMinGlobalLimited(1).setMaxGlobalLimited(4))
                                    .or(Predicates.abilities(CTPPPartAbility.INPUT_KINETIC)
                                            .setMinGlobalLimited(1).setMaxGlobalLimited(4)))
                            .where('@', Predicates.controller(Predicates.blocks(definition.get())))
                            .where(' ', Predicates.air())
                            .build())
                    .shapeInfo(definition -> MultiblockShapeInfo.builder()
                            .aisle("CCCCCCC", "CFI@OEC", "CGGGGGC")
                            .aisle("CSSSSSC", "G     G", "G     G")
                            .aisle("CSSSSSC", "G     G", "G     G")
                            .aisle("CSSSSSC", "G     G", "G     G")
                            .aisle("CSSSSSC", "G     G", "G     G")
                            .aisle("CSSSSSC", "G     G", "G     G")
                            .aisle("CCCKCCC", "CGGGGGC", "CGGGGGC")
                            .where('C', AllBlocks.COPPER_CASING.get())
                            .where('S', CTPPBlocks.STEEL_CASING.get())
                            .where('G', GTBlocks.CASING_TEMPERED_GLASS.get())
                            .where('F', GTMachines.FLUID_IMPORT_HATCH[GTValues.LV], Direction.NORTH)
                            .where('I', GTMachines.ITEM_IMPORT_BUS[GTValues.LV], Direction.NORTH)
                            .where('O', GTMachines.ITEM_EXPORT_BUS[GTValues.LV], Direction.NORTH)
                            .where('E', GTMachines.FLUID_EXPORT_HATCH[GTValues.LV], Direction.NORTH)
                            .where('K', CTPPMachines.KINETIC_INPUT_BOX[GTValues.LV], Direction.SOUTH)
                            .where('@', definition, Direction.NORTH)
                            .where(' ', Blocks.AIR)
                            .build())
                    .hasBER(true)
                    .modelProperty(GTMachineModelProperties.RECIPE_LOGIC_STATUS, WorkLogic.Status.IDLE)
                    .model(GTMachineModels.createWorkableCasingMachineModel(
                            Create.asResource("block/copper_casing"),
                            GTCEu.id("block/multiblock/gcym/large_chemical_bath"))
                            .andThen(b -> b.addDynamicRenderer(OreWashingPoolFluidRender::new)))
                    .register());
    // public static MultiblockMachineDefinition TEST = REGISTRATE.multiblock("test", ComplexRotatingMachine::new)
    // .rotationState(RotationState.ALL)
    // .recipeType(CTPPRecipeTypes.BOOM_OF_CREATE)
    // .appearanceBlock(CASING_STEEL_SOLID)
    // .pattern(definition -> FactoryStaticBlockPattern.start()
    // .aisle("A###B", "#####", "#####", "#####", "E###F")
    // .aisle("#####", "#III#", "#III#", "#III#", "#####")
    // .aisle("#####", "#III#", "#III#", "#III#", "#####")
    // .aisle("#####", "#III#", "#I@I#", "#III#", "#####")
    // .aisle("C###D", "#####", "#####", "#####", "G###H")
    // .where("A", Predicates.blocks(CASING_STEEL_SOLID.get()), false, 0)
    // .where("B", Predicates.blocks(CASING_STEEL_SOLID.get()), false, 1)
    // .where("C", Predicates.blocks(CASING_STEEL_SOLID.get()), false, 2)
    // .where("D", Predicates.blocks(CASING_STEEL_SOLID.get()), false, 3)
    // .where("E", Predicates.blocks(CASING_STEEL_SOLID.get()), false, 4)
    // .where("F", Predicates.blocks(CASING_STEEL_SOLID.get()), false, 5)
    // .where("G", Predicates.blocks(CASING_STEEL_SOLID.get()), false, 6)
    // .where("H", Predicates.blocks(CASING_STEEL_SOLID.get()), false, 7)
    // .where("I", Predicates.blocks(CASING_STEEL_SOLID.get())
    // .or(Predicates.autoAbilities(definition.getRecipeTypes())))
    // .where("@", Predicates.controller(Predicates.blocks(definition.get())))
    // .where("#", Predicates.any())
    // .build())
    // .workableCasingModel(GTCEu.id("block/casings/solid/machine_casing_solid_steel"),
    // GTCEu.id("block/multiblock/generator/large_steam_turbine"))
    // .register();
}
