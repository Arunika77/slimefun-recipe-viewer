package id.arunika.sfrecipes;

import id.arunika.sfrecipes.data.CraftPlanner;
import id.arunika.sfrecipes.data.CraftPlanner.CraftStep;
import id.arunika.sfrecipes.data.CraftPlanner.PlanResult;
import id.arunika.sfrecipes.data.CraftPlanner.RawMaterial;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.data.SlimefunData;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class CraftPlannerTest {
    private static RecipeIndex index;

    @BeforeAll
    static void init() {
        index = new RecipeIndex(SlimefunData.loadFromClasspath());
    }

    @Test
    void reinforcedAlloy16AggregatesDamascusTo32() {
        PlanResult plan = CraftPlanner.plan(index, "REINFORCED_ALLOY_INGOT", 16, null, Set.of());

        CraftStep damascus = plan.steps().stream()
                .filter(s -> "DAMASCUS_STEEL_INGOT".equals(s.itemKey()))
                .findFirst()
                .orElseThrow();
        assertEquals(32, damascus.totalDemand());
        assertEquals(32, damascus.toCraft());
        assertEquals(32, damascus.produced());

        CraftStep steel = plan.steps().stream()
                .filter(s -> "STEEL_INGOT".equals(s.itemKey()))
                .findFirst()
                .orElseThrow();
        assertEquals(32, steel.toCraft());

        CraftStep carbon = plan.steps().stream()
                .filter(s -> "CARBON".equals(s.itemKey()))
                .findFirst()
                .orElseThrow();
        assertEquals(128, carbon.toCraft());

        RawMaterial coal = plan.rawMaterials().stream()
                .filter(r -> "minecraft:coal".equals(r.key()))
                .findFirst()
                .orElseThrow();
        assertEquals(1024, coal.totalNeeded());

        // Bottom-up order: Damascus Steel must appear BEFORE Hardened Metal which appears BEFORE Reinforced Alloy
        List<String> keys = plan.steps().stream().map(CraftStep::itemKey).toList();
        int idxDam = keys.indexOf("DAMASCUS_STEEL_INGOT");
        int idxHard = keys.indexOf("HARDENED_METAL_INGOT");
        int idxReinf = keys.indexOf("REINFORCED_ALLOY_INGOT");
        assertTrue(idxDam >= 0 && idxDam < idxHard && idxHard < idxReinf, "Steps must be strictly bottom-up: " + keys);
    }

    @Test
    void electricMotorAggregatesCopperWireAndSurplus() {
        PlanResult plan1 = CraftPlanner.plan(index, "ELECTRIC_MOTOR", 1, null, Set.of());
        CraftStep wire1 = plan1.steps().stream()
                .filter(s -> "COPPER_WIRE".equals(s.itemKey()))
                .findFirst()
                .orElseThrow();
        assertEquals(6, wire1.toCraft());
        assertEquals(1, wire1.batches());
        assertEquals(8, wire1.produced());
        assertEquals(2, wire1.surplus());

        PlanResult plan4 = CraftPlanner.plan(index, "ELECTRIC_MOTOR", 4, null, Set.of());
        CraftStep wire4 = plan4.steps().stream()
                .filter(s -> "COPPER_WIRE".equals(s.itemKey()))
                .findFirst()
                .orElseThrow();
        assertEquals(24, wire4.toCraft());
        assertEquals(3, wire4.batches());

        CraftStep copper4 = plan4.steps().stream()
                .filter(s -> "COPPER_INGOT".equals(s.itemKey()))
                .findFirst()
                .orElseThrow();
        // 3 batches Copper Wire (9 copper ingots) + 4x Battery (8 copper ingots) = 17 Copper Ingot
        assertEquals(17, copper4.toCraft());
    }

    @Test
    void inventorySubtractionReducesRemainingCraftAndRawMaterials() {
        PlanResult plan = CraftPlanner.plan(
                index,
                "REINFORCED_ALLOY_INGOT",
                16,
                Map.of("DAMASCUS_STEEL_INGOT", 16),
                Set.of()
        );
        CraftStep damascus = plan.steps().stream()
                .filter(s -> "DAMASCUS_STEEL_INGOT".equals(s.itemKey()))
                .findFirst()
                .orElseThrow();
        assertEquals(32, damascus.totalDemand());
        assertEquals(16, damascus.usedFromInventory());
        assertEquals(16, damascus.toCraft());

        // With 16 Damascus already in inventory, we save 16 Steel + 16 Carbon = 32 Carbon = 256 Coal (1024 -> 768)
        RawMaterial coal = plan.rawMaterials().stream()
                .filter(r -> "minecraft:coal".equals(r.key()))
                .findFirst()
                .orElseThrow();
        assertEquals(768, coal.remaining());
    }

    @Test
    void allItemsPlanCleanlyWithZeroCycles() {
        for (String key : index.database().items().keySet()) {
            PlanResult res = CraftPlanner.plan(index, key, 1, null, Set.of());
            assertNotNull(res);
            assertEquals(key, res.targetKey());
            for (RawMaterial raw : res.rawMaterials()) {
                assertTrue(raw.totalNeeded() >= 0, "Overflow in rawNeeded for " + key + ": " + raw.key());
            }
            for (CraftStep step : res.steps()) {
                assertTrue(step.toCraft() >= 0, "Overflow in toCraft for " + key + ": " + step.itemKey());
            }
        }
    }

    @Test
    void compressedVirtualGardenX64BreaksDownThroughTiersTo64BaseMachines() {
        PlanResult plan = CraftPlanner.plan(index, "SUPREME_VIRTUAL_GARDEN_I_X64", 1, null, Set.of());
        Map<String, Integer> byKey = new java.util.LinkedHashMap<>();
        for (CraftStep step : plan.steps()) {
            byKey.put(step.itemKey(), step.toCraft());
        }
        assertEquals(64, byKey.get("SUPREME_VIRTUAL_GARDEN_I"));
        assertEquals(8, byKey.get("SUPREME_VIRTUAL_GARDEN_I_X8"));
        assertEquals(4, byKey.get("SUPREME_VIRTUAL_GARDEN_I_X16"));
        assertEquals(2, byKey.get("SUPREME_VIRTUAL_GARDEN_I_X32"));
        assertEquals(1, byKey.get("SUPREME_VIRTUAL_GARDEN_I_X64"));

        List<String> keys = plan.steps().stream().map(CraftStep::itemKey).toList();
        assertTrue(keys.indexOf("SUPREME_VIRTUAL_GARDEN_I") < keys.indexOf("SUPREME_VIRTUAL_GARDEN_I_X8"));
        assertTrue(keys.indexOf("SUPREME_VIRTUAL_GARDEN_I_X8") < keys.indexOf("SUPREME_VIRTUAL_GARDEN_I_X16"));
        assertTrue(keys.indexOf("SUPREME_VIRTUAL_GARDEN_I_X16") < keys.indexOf("SUPREME_VIRTUAL_GARDEN_I_X32"));
        assertTrue(keys.indexOf("SUPREME_VIRTUAL_GARDEN_I_X32") < keys.indexOf("SUPREME_VIRTUAL_GARDEN_I_X64"));
    }

    @Test
    void magicFishRefineryIIIX64BreaksDownThroughRefineryTiersAndAquaCore() {
        PlanResult plan = CraftPlanner.plan(index, "MF_FISH_REFINERY_3_X64", 1, null, Set.of());
        Map<String, Integer> byKey = new java.util.LinkedHashMap<>();
        for (CraftStep step : plan.steps()) {
            byKey.put(step.itemKey(), step.toCraft());
        }
        assertEquals(64, byKey.get("MF_FISH_REFINERY_1"));
        assertEquals(64, byKey.get("MF_FISH_REFINERY_2"));
        assertEquals(64, byKey.get("MF_FISH_REFINERY_3"));
        assertEquals(8, byKey.get("MF_FISH_REFINERY_3_X8"));
        assertEquals(4, byKey.get("MF_FISH_REFINERY_3_X16"));
        assertEquals(2, byKey.get("MF_FISH_REFINERY_3_X32"));
        assertEquals(1, byKey.get("MF_FISH_REFINERY_3_X64"));
        // 64x Refinery I + 64x Refinery II + 64x Refinery III each need 1x Aqua Core = 192 total
        assertEquals(192, byKey.get("MF_AQUA_CORE"));
    }

    @Test
    void infinityIngotBreaksDownCompositeAndBaseSingularitiesToRawMaterials() {
        PlanResult plan = CraftPlanner.plan(index, "IE_INFINITY_INGOT", 1, null, Set.of());
        List<String> keys = plan.steps().stream().map(CraftStep::itemKey).toList();
        for (String expected : new String[]{
                "IE_EARTH_SINGULARITY", "IE_FORTUNE_SINGULARITY",
                "IE_MAGIC_SINGULARITY", "IE_METAL_SINGULARITY",
                "IE_IRON_SINGULARITY", "IE_VOID_INGOT", "IE_INFINITY_INGOT"
        }) {
            assertTrue(keys.contains(expected), "Missing Infinity Ingot dependency: " + expected);
        }
        assertTrue(keys.indexOf("IE_IRON_SINGULARITY") < keys.indexOf("IE_EARTH_SINGULARITY"));
        assertTrue(keys.indexOf("IE_EARTH_SINGULARITY") < keys.indexOf("IE_INFINITY_INGOT"));

        int ironNeeded = plan.rawMaterials().stream()
                .filter(r -> "minecraft:iron_ingot".equals(r.key()))
                .mapToInt(RawMaterial::totalNeeded)
                .sum();
        int diamondNeeded = plan.rawMaterials().stream()
                .filter(r -> "minecraft:diamond".equals(r.key()))
                .mapToInt(RawMaterial::totalNeeded)
                .sum();
        assertTrue(ironNeeded >= 2000, "Expected >= 2000 iron_ingot, got " + ironNeeded);
        assertTrue(diamondNeeded >= 500, "Expected >= 500 diamond, got " + diamondNeeded);
    }

    @Test
    void supremeCoreOfAlloyBreaksDownAllNineResourceCoresAndVanillaBase() {
        PlanResult plan = CraftPlanner.plan(index, "SUPREME_CORE_OF_ALLOY", 1, null, Set.of());
        List<String> keys = plan.steps().stream().map(CraftStep::itemKey).toList();
        assertTrue(keys.contains("SUPREME_CORE_COAL"));
        assertTrue(keys.contains("SUPREME_CORE_NETHERITE"));
        assertTrue(keys.indexOf("SUPREME_CORE_COAL") < keys.indexOf("SUPREME_CORE_OF_ALLOY"));
        // 64x SUPREME_CORE_COAL * 9 slots * 64 coal = 36,864 coal needed
        RawMaterial coal = plan.rawMaterials().stream()
                .filter(r -> "minecraft:coal".equals(r.key()))
                .findFirst()
                .orElseThrow();
        assertEquals(36864, coal.totalNeeded());
    }

    @Test
    void networksInfinityCellAndDrawerModelBreakDownCleanly() {
        PlanResult cellPlan = CraftPlanner.plan(index, "NTW_EXPANSION_CELL_INFINITY", 1, null, Set.of());
        List<String> keys = cellPlan.steps().stream().map(CraftStep::itemKey).toList();
        for (String expected : new String[]{
                "NTW_SYNTHETIC_EMERALD_SHARD", "NTW_OPTIC_CABLE", "NTW_CELL",
                "NTW_EXPANSION_CELL_1", "NTW_EXPANSION_CELL_15", "NTW_EXPANSION_CELL_INFINITY"
        }) {
            assertTrue(keys.contains(expected), "Missing Infinity Cell step: " + expected);
        }
        assertTrue(keys.indexOf("NTW_CELL") < keys.indexOf("NTW_EXPANSION_CELL_1"));
        assertTrue(keys.indexOf("NTW_EXPANSION_CELL_15") < keys.indexOf("NTW_EXPANSION_CELL_INFINITY"));
        assertFalse(cellPlan.rawMaterials().isEmpty());

        PlanResult drawerModelPlan = CraftPlanner.plan(index, "NTW_EXPANSION_CARGO_STORAGE_UNIT_6_MODEL", 1, null, Set.of());
        List<String> dKeys = drawerModelPlan.steps().stream().map(CraftStep::itemKey).toList();
        assertTrue(dKeys.contains("NTW_QUANTUM_STORAGE_3"));
        assertTrue(dKeys.contains("NTW_EXPANSION_CARGO_STORAGE_UNIT_6"));
        assertTrue(dKeys.contains("NTW_EXPANSION_CARGO_STORAGE_UNIT_6_MODEL"));
    }

    @Test
    void automatedProgressionSkipsSubStepsAndExpandsAsLeafButAllowsRootPlanning() {
        PlanResult manual = CraftPlanner.plan(index, "REINFORCED_ALLOY_INGOT", 16, null, Set.of(), Set.of());
        assertTrue(manual.steps().stream().anyMatch(s -> "DURALUMIN_INGOT".equals(s.itemKey())));
        int manualAluminumIngot = manual.steps().stream()
                .filter(s -> "ALUMINUM_INGOT".equals(s.itemKey()))
                .mapToInt(CraftStep::totalDemand)
                .sum();
        int manualAluminumDust = manual.rawMaterials().stream()
                .filter(r -> "ALUMINUM_DUST".equals(r.key()))
                .mapToInt(RawMaterial::totalNeeded)
                .sum();

        PlanResult withAuto = CraftPlanner.plan(index, "REINFORCED_ALLOY_INGOT", 16, null, Set.of(), Set.of("DURALUMIN_INGOT"));
        assertFalse(withAuto.steps().stream().anyMatch(s -> "DURALUMIN_INGOT".equals(s.itemKey())),
                "Automated Duralumin Ingot should not appear as a craft step");
        int autoAluminumIngot = withAuto.steps().stream()
                .filter(s -> "ALUMINUM_INGOT".equals(s.itemKey()))
                .mapToInt(CraftStep::totalDemand)
                .sum();
        assertTrue(autoAluminumIngot < manualAluminumIngot,
                "Aluminum Ingot step demand should decrease when Duralumin Ingot is auto-produced");

        RawMaterial autoDuralumin = withAuto.rawMaterials().stream()
                .filter(r -> "DURALUMIN_INGOT".equals(r.key()))
                .findFirst()
                .orElseThrow();
        assertEquals(16, autoDuralumin.totalNeeded());
        assertTrue(autoDuralumin.automated());

        int autoAluminumDust = withAuto.rawMaterials().stream()
                .filter(r -> "ALUMINUM_DUST".equals(r.key()))
                .mapToInt(RawMaterial::totalNeeded)
                .sum();
        assertTrue(autoAluminumDust < manualAluminumDust,
                "Expected fewer Aluminum Dust needed when Duralumin Ingot is auto-produced");

        PlanResult withHardenedAuto = CraftPlanner.plan(index, "REINFORCED_ALLOY_INGOT", 16, null, Set.of(), Set.of("HARDENED_METAL_INGOT"));
        assertFalse(withHardenedAuto.steps().stream().anyMatch(s -> "HARDENED_METAL_INGOT".equals(s.itemKey())));
        assertFalse(withHardenedAuto.steps().stream().anyMatch(s -> "DURALUMIN_INGOT".equals(s.itemKey())));
        assertFalse(withHardenedAuto.steps().stream().anyMatch(s -> "ALUMINUM_BRONZE_INGOT".equals(s.itemKey())));
        assertFalse(withHardenedAuto.steps().stream().anyMatch(s -> "ALUMINUM_INGOT".equals(s.itemKey())));

        // Planning the automated item itself as the root target must still show its full recipe!
        PlanResult rootPlan = CraftPlanner.plan(index, "DURALUMIN_INGOT", 4, null, Set.of(), Set.of("DURALUMIN_INGOT"));
        assertTrue(rootPlan.steps().stream().anyMatch(s -> "DURALUMIN_INGOT".equals(s.itemKey())));
    }

    @Test
    void smgCompressedEndStoneGeneratorBreaksDownCleanly() {
        PlanResult plan = CraftPlanner.plan(index, "SMG_GENERATOR_END_STONE_X64", 1, null, Set.of());
        List<String> keys = plan.steps().stream().map(CraftStep::itemKey).toList();
        assertTrue(keys.contains("REINFORCED_ALLOY_INGOT"));
        assertTrue(keys.contains("SMG_GENERATOR_STONE"));
        assertTrue(keys.contains("SMG_GENERATOR_END_STONE"));
        assertTrue(keys.contains("SMG_GENERATOR_END_STONE_X64"));
        assertTrue(keys.indexOf("SMG_GENERATOR_END_STONE") < keys.indexOf("SMG_GENERATOR_END_STONE_X64"));
    }

    @Test
    void gceCompressedExcitationChamber3X64BreaksDownCleanlyAndChickenDropsStayLeaves() {
        PlanResult plan = CraftPlanner.plan(index, "GCE_EXCITATION_CHAMBER_3_X64", 1, null, Set.of());
        Map<String, Integer> byKey = new java.util.LinkedHashMap<>();
        for (CraftStep step : plan.steps()) {
            byKey.put(step.itemKey(), step.toCraft());
        }
        assertEquals(64, byKey.get("GCE_EXCITATION_CHAMBER"));
        assertEquals(64, byKey.get("GCE_EXCITATION_CHAMBER_2"));
        assertEquals(64, byKey.get("GCE_EXCITATION_CHAMBER_3"));
        assertEquals(8, byKey.get("GCE_EXCITATION_CHAMBER_3_X8"));
        assertEquals(4, byKey.get("GCE_EXCITATION_CHAMBER_3_X16"));
        assertEquals(2, byKey.get("GCE_EXCITATION_CHAMBER_3_X32"));
        assertEquals(1, byKey.get("GCE_EXCITATION_CHAMBER_3_X64"));

        List<String> keys = plan.steps().stream().map(CraftStep::itemKey).toList();
        assertTrue(keys.indexOf("GCE_EXCITATION_CHAMBER") < keys.indexOf("GCE_EXCITATION_CHAMBER_2"));
        assertTrue(keys.indexOf("GCE_EXCITATION_CHAMBER_2") < keys.indexOf("GCE_EXCITATION_CHAMBER_3"));
        assertTrue(keys.indexOf("GCE_EXCITATION_CHAMBER_3") < keys.indexOf("GCE_EXCITATION_CHAMBER_3_X8"));
        assertTrue(keys.indexOf("GCE_EXCITATION_CHAMBER_3_X32") < keys.indexOf("GCE_EXCITATION_CHAMBER_3_X64"));

        var sulfatePrimary = CraftPlanner.selectPrimaryRecipe(index, "SULFATE", false);
        assertNotNull(sulfatePrimary);
        assertEquals("ORE_CRUSHER", sulfatePrimary.recipeType(),
                "SULFATE primary craft recipe must remain ORE_CRUSHER, not GCE_FROM_CHICKEN");
        assertNull(CraftPlanner.selectPrimaryRecipe(index, "GCE_WATER_EGG", false));
        assertNull(CraftPlanner.selectPrimaryRecipe(index, "GCE_NETHERITE_CHICKEN_ICON", false));
        assertNull(CraftPlanner.selectPrimaryRecipe(index, "GCE_COAL_CHICKEN_ICON", false));
    }

    @Test
    void multiTargetCargoPlanAggregatesSharedCargoMotorsAndRawMaterials() {
        Map<String, Integer> cargoTargets = new java.util.LinkedHashMap<>();
        cargoTargets.put("CARGO_MANAGER", 1);
        cargoTargets.put("CARGO_CONNECTOR_NODE", 16);
        cargoTargets.put("CARGO_INPUT_NODE", 8);
        cargoTargets.put("CARGO_OUTPUT_NODE", 8);

        PlanResult multi = CraftPlanner.planMulti(index, cargoTargets, null, Set.of(), Set.of());
        assertTrue(multi.isMultiTarget());
        assertEquals(4, multi.targets().size());
        assertEquals(cargoTargets, multi.targets());

        // Expected Cargo Motor demand = sum across each individual single-target plan
        int expectedMotors = 0;
        for (var e : cargoTargets.entrySet()) {
            PlanResult single = CraftPlanner.plan(index, e.getKey(), e.getValue(), null, Set.of());
            expectedMotors += single.steps().stream()
                    .filter(s -> "CARGO_MOTOR".equals(s.itemKey()))
                    .mapToInt(CraftStep::totalDemand)
                    .sum();
        }
        List<CraftStep> motorSteps = multi.steps().stream()
                .filter(s -> "CARGO_MOTOR".equals(s.itemKey()))
                .toList();
        assertEquals(1, motorSteps.size(), "Shared Cargo Motor must aggregate into ONE step");
        assertEquals(expectedMotors, motorSteps.get(0).totalDemand());

        List<String> stepKeys = multi.steps().stream().map(CraftStep::itemKey).toList();
        int idxMotor = stepKeys.indexOf("CARGO_MOTOR");
        assertTrue(idxMotor >= 0);
        assertTrue(idxMotor < stepKeys.indexOf("CARGO_MANAGER"));
        assertTrue(idxMotor < stepKeys.indexOf("CARGO_INPUT_NODE"));
        assertTrue(idxMotor < stepKeys.indexOf("CARGO_OUTPUT_NODE"));

        // Nested target test: Cargo Manager (1) + Cargo Motor (4 extra) aggregates into 1 step (even if motor automated!)
        int mgrMotorNeed = CraftPlanner.plan(index, "CARGO_MANAGER", 1, null, Set.of())
                .steps().stream().filter(s -> "CARGO_MOTOR".equals(s.itemKey()))
                .mapToInt(CraftStep::totalDemand).sum();
        Map<String, Integer> nested = new java.util.LinkedHashMap<>();
        nested.put("CARGO_MANAGER", 1);
        nested.put("CARGO_MOTOR", 4);
        PlanResult nestedPlan = CraftPlanner.planMulti(index, nested, null, Set.of(), Set.of("CARGO_MOTOR"));
        CraftStep nestedMotor = nestedPlan.steps().stream()
                .filter(s -> "CARGO_MOTOR".equals(s.itemKey()))
                .findFirst()
                .orElseThrow();
        assertEquals(mgrMotorNeed + 4, nestedMotor.totalDemand());
    }

    @Test
    void foxyMachinesCompressedGoldRefineryX64AndNonCraftGuardsWork() {
        PlanResult plan = CraftPlanner.plan(index, "ELECTRIC_GOLD_REFINERY_X64", 1, null, Set.of());
        Map<String, Integer> byKey = new java.util.LinkedHashMap<>();
        for (CraftStep step : plan.steps()) {
            byKey.put(step.itemKey(), step.toCraft());
        }
        assertEquals(64, byKey.get("ELECTRIC_GOLD_REFINERY"));
        assertEquals(8, byKey.get("ELECTRIC_GOLD_REFINERY_X8"));
        assertEquals(4, byKey.get("ELECTRIC_GOLD_REFINERY_X16"));
        assertEquals(2, byKey.get("ELECTRIC_GOLD_REFINERY_X32"));
        assertEquals(1, byKey.get("ELECTRIC_GOLD_REFINERY_X64"));

        assertNull(CraftPlanner.selectPrimaryRecipe(index, "BLOOD", false));
        assertNull(CraftPlanner.selectPrimaryRecipe(index, "PIXIE_QUEEN_HEART", false));
        var gold24k = CraftPlanner.selectPrimaryRecipe(index, "GOLD_24K", false);
        assertNotNull(gold24k);
        assertNotEquals("FOXY_ELECTRIC_GOLD_REFINERY", gold24k.recipeType());
    }

    @Test
    void fluffyMachinesCompressedSmartFactoryAndBarrelChainWork() {
        PlanResult sfPlan = CraftPlanner.plan(index, "SMART_FACTORY_X64", 1, null, Set.of());
        Map<String, Integer> sfByKey = new java.util.LinkedHashMap<>();
        for (CraftStep step : sfPlan.steps()) {
            sfByKey.put(step.itemKey(), step.toCraft());
        }
        assertEquals(64, sfByKey.get("SMART_FACTORY"));
        assertEquals(8, sfByKey.get("SMART_FACTORY_X8"));
        assertEquals(4, sfByKey.get("SMART_FACTORY_X16"));
        assertEquals(2, sfByKey.get("SMART_FACTORY_X32"));
        assertEquals(1, sfByKey.get("SMART_FACTORY_X64"));

        List<String> sfKeys = sfPlan.steps().stream().map(CraftStep::itemKey).toList();
        assertTrue(sfKeys.indexOf("SMART_FACTORY") < sfKeys.indexOf("SMART_FACTORY_X8"));
        assertTrue(sfKeys.indexOf("SMART_FACTORY_X8") < sfKeys.indexOf("SMART_FACTORY_X16"));
        assertTrue(sfKeys.indexOf("SMART_FACTORY_X16") < sfKeys.indexOf("SMART_FACTORY_X32"));
        assertTrue(sfKeys.indexOf("SMART_FACTORY_X32") < sfKeys.indexOf("SMART_FACTORY_X64"));

        PlanResult barrelPlan = CraftPlanner.plan(index, "BOTTOMLESS_FLUFFY_BARREL", 1, null, Set.of());
        Map<String, Integer> bByKey = new java.util.LinkedHashMap<>();
        for (CraftStep step : barrelPlan.steps()) {
            bByKey.put(step.itemKey(), step.toCraft());
        }
        assertEquals(32, bByKey.get("SMALL_FLUFFY_BARREL"));
        assertEquals(16, bByKey.get("MEDIUM_FLUFFY_BARREL"));
        assertEquals(8, bByKey.get("BIG_FLUFFY_BARREL"));
        assertEquals(4, bByKey.get("LARGE_FLUFFY_BARREL"));
        assertEquals(2, bByKey.get("MASSIVE_FLUFFY_BARREL"));
        assertEquals(1, bByKey.get("BOTTOMLESS_FLUFFY_BARREL"));

        RawMaterial vanillaBarrel = barrelPlan.rawMaterials().stream()
                .filter(r -> "minecraft:barrel".equals(r.key()))
                .findFirst()
                .orElseThrow();
        assertEquals(64, vanillaBarrel.totalNeeded());

        var reinforcedPrimary = CraftPlanner.selectPrimaryRecipe(index, "REINFORCED_ALLOY_INGOT", false);
        assertNotNull(reinforcedPrimary);
        assertEquals("SMELTERY", reinforcedPrimary.recipeType());
        assertNull(CraftPlanner.selectPrimaryRecipe(index, "SIFTED_ORE", false));
    }

    @Test
    void dynaTechTesseractEndGrowthChamberAndCompressedApiaryBreakDownCleanly() {
        PlanResult gcPlan = CraftPlanner.plan(index, "DYNATECH_END_GROWTH_CHAMBER_MARK_2_X64", 1, null, Set.of());
        Map<String, Integer> gcByKey = new java.util.LinkedHashMap<>();
        for (CraftStep step : gcPlan.steps()) {
            gcByKey.put(step.itemKey(), step.toCraft());
        }
        assertEquals(64, gcByKey.get("DYNATECH_END_GROWTH_CHAMBER_MARK_2"));
        assertEquals(8, gcByKey.get("DYNATECH_END_GROWTH_CHAMBER_MARK_2_X8"));
        assertEquals(4, gcByKey.get("DYNATECH_END_GROWTH_CHAMBER_MARK_2_X16"));
        assertEquals(2, gcByKey.get("DYNATECH_END_GROWTH_CHAMBER_MARK_2_X32"));
        assertEquals(1, gcByKey.get("DYNATECH_END_GROWTH_CHAMBER_MARK_2_X64"));
        assertEquals(128, gcByKey.get("DYNATECH_END_GROWTH_CHAMBER"));
        assertEquals(128, gcByKey.get("DYNATECH_GROWTH_CHAMBER"));

        PlanResult apiaryPlan = CraftPlanner.plan(index, "DYNATECH_GOLD_24KMINERALIZED_APIARY_X64", 1, null, Set.of());
        Map<String, Integer> apByKey = new java.util.LinkedHashMap<>();
        for (CraftStep step : apiaryPlan.steps()) {
            apByKey.put(step.itemKey(), step.toCraft());
        }
        assertEquals(64, apByKey.get("DYNATECH_GOLD_24KMINERALIZED_APIARY"));
        assertEquals(64, apByKey.get("DYNATECH_MATERIAL_HIVE"));
        // 192 direct (3 per apiary) + 512 via 128x LARGE_CAPACITOR -> 512x REINFORCED_ALLOY_INGOT
        assertEquals(704, apByKey.get("GOLD_24K"));
        // 128 direct + 64 via 64x DYNATECH_MATERIAL_HIVE
        assertEquals(192, apByKey.get("DYNATECH_MACHINE_SCRAP"));
        assertEquals(64, apByKey.get("DYNATECH_VEX_GEM"));

        PlanResult tessPlan = CraftPlanner.plan(index, "DYNATECH_TESSERACT", 2, null, Set.of());
        List<String> tessKeys = tessPlan.steps().stream().map(CraftStep::itemKey).toList();
        assertTrue(tessKeys.contains("DYNATECH_WOOD_MACHINE_CORE"));
        assertTrue(tessKeys.contains("DYNATECH_ENCHANTED_MACHINE_CORE"));
        assertTrue(tessKeys.contains("DYNATECH_TESSERACT"));
        assertTrue(tessKeys.indexOf("DYNATECH_WOOD_MACHINE_CORE") < tessKeys.indexOf("DYNATECH_ENCHANTED_MACHINE_CORE"));
        assertTrue(tessKeys.indexOf("DYNATECH_ENCHANTED_MACHINE_CORE") < tessKeys.indexOf("DYNATECH_TESSERACT"));

        var goldPrimary = CraftPlanner.selectPrimaryRecipe(index, "GOLD_24K", false);
        assertNotNull(goldPrimary);
        assertNotEquals("DYNATECH_MINERALIZED_APIARY", goldPrimary.recipeType());
        assertNotEquals("DYNATECH_MATERIAL_HIVE", goldPrimary.recipeType());
        assertNull(CraftPlanner.selectPrimaryRecipe(index, "DYNATECH_DEGRADED_WATER_MILL", false));
    }

    @Test
    void cultivationFoodAndCompressedClocheBreakDownCleanly() {
        PlanResult clochePlan = CraftPlanner.plan(index, "CLT_GARDEN_CLOCHE_X64", 1, null, Set.of());
        Map<String, Integer> clByKey = new java.util.LinkedHashMap<>();
        for (CraftStep step : clochePlan.steps()) {
            clByKey.put(step.itemKey(), step.toCraft());
        }
        assertEquals(64, clByKey.get("CLT_GARDEN_CLOCHE"));
        assertEquals(8, clByKey.get("CLT_GARDEN_CLOCHE_X8"));
        assertEquals(4, clByKey.get("CLT_GARDEN_CLOCHE_X16"));
        assertEquals(2, clByKey.get("CLT_GARDEN_CLOCHE_X32"));
        assertEquals(1, clByKey.get("CLT_GARDEN_CLOCHE_X64"));

        PlanResult pizzaPlan = CraftPlanner.plan(index, "CLT_PIZZA_PEPPERONI", 2, null, Set.of());
        Map<String, Integer> pByKey = new java.util.LinkedHashMap<>();
        for (CraftStep step : pizzaPlan.steps()) {
            pByKey.put(step.itemKey(), step.toCraft());
        }
        assertEquals(2, pByKey.get("CLT_SLICED_PEPPERONI"));
        assertEquals(2, pByKey.get("CLT_PEPPERONI"));
        assertEquals(6, pByKey.get("CLT_DOUGH"));
        assertEquals(6, pByKey.get("CLT_BLENDED_TOMATO"));
        assertNull(CraftPlanner.selectPrimaryRecipe(index, "CLT_PLANT_DIAMOND", false));
        assertNull(CraftPlanner.selectPrimaryRecipe(index, "CLT_TOMATO", false));
    }

    @Test
    void formatStackSuffixAndFormatStacksHandleBelowExactAndAboveStack() {
        assertEquals("", CraftPlanner.formatStackSuffix(0));
        assertEquals("", CraftPlanner.formatStackSuffix(1));
        assertEquals("", CraftPlanner.formatStackSuffix(63));
        assertEquals("1st", CraftPlanner.formatStackSuffix(64));
        assertEquals("1st+26", CraftPlanner.formatStackSuffix(90));
        assertEquals("2st", CraftPlanner.formatStackSuffix(128));
        assertEquals("2st+22", CraftPlanner.formatStackSuffix(150));

        assertEquals("0", CraftPlanner.formatStacks(0));
        assertEquals("1", CraftPlanner.formatStacks(1));
        assertEquals("63", CraftPlanner.formatStacks(63));
        assertEquals("64 (1st)", CraftPlanner.formatStacks(64));
        assertEquals("90 (1st+26)", CraftPlanner.formatStacks(90));
        assertEquals("128 (2st)", CraftPlanner.formatStacks(128));
        assertEquals("150 (2st+22)", CraftPlanner.formatStacks(150));
    }

    @Test
    void formatStepBadgeIncludesStackBreakdownWhenEnabled() {
        CraftStep small = new CraftStep(1, "BRONZE_INGOT", "Bronze Ingot", "SMELTERY", null,
                16, 0, 16, 16, 16, 0, false, Map.of());
        assertEquals("x16", CraftPlanner.formatStepBadge(small, false, false));
        assertEquals("x16", CraftPlanner.formatStepBadge(small, false, true));

        CraftStep exactStack = new CraftStep(1, "BRONZE_INGOT", "Bronze Ingot", "SMELTERY", null,
                64, 0, 64, 64, 64, 0, false, Map.of());
        assertEquals("x64", CraftPlanner.formatStepBadge(exactStack, false, false));
        assertEquals("x64 (1st)", CraftPlanner.formatStepBadge(exactStack, false, true));

        CraftStep overStack = new CraftStep(1, "BRONZE_INGOT", "Bronze Ingot", "SMELTERY", null,
                90, 0, 90, 90, 90, 0, false, Map.of());
        assertEquals("x90", CraftPlanner.formatStepBadge(overStack, false, false));
        assertEquals("x90 (1st+26)", CraftPlanner.formatStepBadge(overStack, false, true));

        CraftStep partialInv = new CraftStep(1, "BRONZE_INGOT", "Bronze Ingot", "SMELTERY", null,
                90, 20, 70, 70, 70, 0, false, Map.of());
        assertEquals("70/90", CraftPlanner.formatStepBadge(partialInv, false, false));
        assertEquals("70/90 (1st+6)", CraftPlanner.formatStepBadge(partialInv, false, true));

        assertEquals("DONE", CraftPlanner.formatStepBadge(overStack, true, true));
    }

    @Test
    void manualChecklistModeNeverAutoCompletesStepsEvenWhenStockPresent() {
        PlanResult manualPlan = CraftPlanner.planMulti(
                index,
                Map.of("REINFORCED_ALLOY_INGOT", 16),
                Map.of("DAMASCUS_STEEL_INGOT", 32, "minecraft:coal", 500),
                Set.of(),
                Set.of(),
                false
        );
        CraftStep damascus = manualPlan.steps().stream()
                .filter(s -> "DAMASCUS_STEEL_INGOT".equals(s.itemKey()))
                .findFirst()
                .orElseThrow();
        assertEquals(32, damascus.totalDemand());
        assertEquals(0, damascus.usedFromInventory());
        assertEquals(32, damascus.toCraft());
        assertFalse(damascus.completed());

        RawMaterial coal = manualPlan.rawMaterials().stream()
                .filter(r -> "minecraft:coal".equals(r.key()))
                .findFirst()
                .orElseThrow();
        assertEquals(1024, coal.totalNeeded());
        assertEquals(500, coal.inInventory());
        assertEquals(524, coal.remaining());

        PlanResult withManualTick = CraftPlanner.planMulti(
                index,
                Map.of("REINFORCED_ALLOY_INGOT", 16),
                Map.of("DAMASCUS_STEEL_INGOT", 32),
                Set.of("DAMASCUS_STEEL_INGOT"),
                Set.of(),
                false
        );
        CraftStep damascusChecked = withManualTick.steps().stream()
                .filter(s -> "DAMASCUS_STEEL_INGOT".equals(s.itemKey()))
                .findFirst()
                .orElseThrow();
        assertTrue(damascusChecked.completed());
        assertEquals(0, damascusChecked.toCraft());
    }

    @Test
    void autoChecklistModeCompletesStepsCoveredByCombinedInvAndChest() {
        Map<String, Integer> combined = id.arunika.sfrecipes.data.PlannerState.combineStock(
                Map.of("DAMASCUS_STEEL_INGOT", 12),
                Map.of("DAMASCUS_STEEL_INGOT", 20, "minecraft:coal", 768)
        );
        PlanResult autoPlan = CraftPlanner.planMulti(
                index,
                Map.of("REINFORCED_ALLOY_INGOT", 16),
                combined,
                Set.of(),
                Set.of(),
                true
        );
        CraftStep damascus = autoPlan.steps().stream()
                .filter(s -> "DAMASCUS_STEEL_INGOT".equals(s.itemKey()))
                .findFirst()
                .orElseThrow();
        assertEquals(32, damascus.usedFromInventory());
        assertEquals(0, damascus.toCraft());

        RawMaterial coal = autoPlan.rawMaterials().stream()
                .filter(r -> "minecraft:coal".equals(r.key()))
                .findFirst()
                .orElseThrow();
        assertEquals(512, coal.totalNeeded());
        assertEquals(512, coal.inInventory());
        assertEquals(0, coal.remaining());
    }

    @Test
    void bumpSkyDevilSwordAndQualityIdentifierBreakDownCleanly() {
        PlanResult swordPlan = CraftPlanner.plan(index, "SKY_DEVIL_SWORD", 1, null, Set.of());
        List<String> swordKeys = swordPlan.steps().stream().map(CraftStep::itemKey).toList();
        assertTrue(swordKeys.containsAll(List.of(
                "MAKE", "OLD_CPU", "CPU", "UPDATE_POWER", "SKY_SWORD", "DEVIL_SWORD", "SKY_DEVIL_SWORD")));
        assertTrue(swordKeys.indexOf("MAKE") < swordKeys.indexOf("OLD_CPU"));
        assertTrue(swordKeys.indexOf("OLD_CPU") < swordKeys.indexOf("CPU"));
        assertTrue(swordKeys.indexOf("CPU") < swordKeys.indexOf("UPDATE_POWER"));
        assertTrue(swordKeys.indexOf("UPDATE_POWER") < swordKeys.indexOf("SKY_DEVIL_SWORD"));
        assertTrue(swordKeys.indexOf("SKY_SWORD") < swordKeys.indexOf("SKY_DEVIL_SWORD"));
        assertTrue(swordKeys.indexOf("DEVIL_SWORD") < swordKeys.indexOf("SKY_DEVIL_SWORD"));

        PlanResult idPlan = CraftPlanner.plan(index, "QUALITY_IDENTIFIER", 1, null, Set.of());
        List<String> idKeys = idPlan.steps().stream().map(CraftStep::itemKey).toList();
        assertTrue(idKeys.containsAll(List.of(
                "MAKE", "OLD_CPU", "CPU", "UPDATE_POWER", "RANDOM_SWORD",
                "COMPRESSED_RANDOM_EQUIPMENT", "QUALITY_IDENTIFIER")));
        assertFalse(idKeys.contains("OLD_COIN"),
                "Primary COMPRESSED_RANDOM_EQUIPMENT recipe should pick RANDOM_SWORD and avoid OLD_COIN");
        assertTrue(idPlan.rawMaterials().stream().noneMatch(r -> "OLD_COIN".equals(r.key())));
        assertTrue(idKeys.indexOf("RANDOM_SWORD") < idKeys.indexOf("COMPRESSED_RANDOM_EQUIPMENT"));
        assertTrue(idKeys.indexOf("COMPRESSED_RANDOM_EQUIPMENT") < idKeys.indexOf("QUALITY_IDENTIFIER"));

        assertNull(CraftPlanner.selectPrimaryRecipe(index, "OLD_COIN", false));
    }

    /** Resep dari Guide server: Workshop butuh 4 Machine Card, dan tiap kartu butuh 1 Assembly Card. */
    @Test
    void machineCardWorkshopCountsItsCards() {
        PlanResult plan = CraftPlanner.plan(index, "NTW_EXPANSION_MACHINE_CARD_WORKSHOP", 1, null, Set.of());
        Map<String, Integer> crafts = new java.util.HashMap<>();
        plan.steps().forEach(s -> crafts.put(s.itemKey(), (int) s.toCraft()));
        assertEquals(4, crafts.get("NTW_EXPANSION_MACHINE_CARD"));
        assertEquals(4, crafts.get("NTW_EXPANSION_ASSEMBLY_CARD"));
        assertEquals(1, crafts.get("NTW_RECIPE_ENCODER"));
        PlanResult drive = CraftPlanner.plan(index, "NTW_EXPANSION_MACHINE_ASSEMBLY_DRIVE", 1, null, Set.of());
        assertTrue(drive.steps().stream().map(CraftStep::itemKey).toList().containsAll(List.of(
                "NTW_EXPANSION_ASSEMBLY_DRIVE", "NTW_AI_CORE", "NTW_AUTO_CRAFTER", "NTW_PUSHER", "NTW_GRABBER")));
    }

    @Test
    void slimeTinkerSmelteryAndModPlateBreakDownWithoutCycles() {
        PlanResult smelteryPlan = CraftPlanner.plan(index, "TINKERS_SMELTERY_CORE", 1, null, Set.of());
        List<String> keys = smelteryPlan.steps().stream().map(CraftStep::itemKey).toList();
        assertTrue(keys.containsAll(List.of("GROUT", "SEARED_BRICK", "SEARED_BRICK_BLOCK", "SMELTERY_CONTROLLER", "SEARED_TANK", "SPOUT", "TINKERS_SMELTERY_CORE")));
        assertTrue(keys.indexOf("GROUT") < keys.indexOf("SEARED_BRICK"));
        assertTrue(keys.indexOf("SEARED_BRICK") < keys.indexOf("SEARED_BRICK_BLOCK"));
        assertTrue(keys.indexOf("SEARED_BRICK_BLOCK") < keys.indexOf("TINKERS_SMELTERY_CORE"));
        assertTrue(smelteryPlan.rawMaterials().stream().anyMatch(r -> "minecraft:clay".equals(r.key())));
        assertTrue(smelteryPlan.rawMaterials().stream().anyMatch(r -> "minecraft:sand".equals(r.key())));
        assertTrue(smelteryPlan.rawMaterials().stream().anyMatch(r -> "minecraft:gravel".equals(r.key())));

        PlanResult tablePlan = CraftPlanner.plan(index, "TINKERS_TABLE", 1, null, Set.of());
        assertTrue(tablePlan.steps().stream().anyMatch(s -> "TINKERS_WORKBENCH".equals(s.itemKey())));

        assertNull(CraftPlanner.selectPrimaryRecipe(index, "REINFORCED_ALLOY_LIQUID", false));
        assertNull(CraftPlanner.selectPrimaryRecipe(index, "REINFORCED_ALLOY_ALLOY", false));
        assertNull(CraftPlanner.selectPrimaryRecipe(index, "BLOCK_CAST_REINFORCED", false));
    }

    @Test
    void fastMachinesBedrockChainBreaksDownCleanly() {
        PlanResult plan = CraftPlanner.plan(index, "FM_FAST_ENHANCED_CRAFTING_TABLE_BEDROCK", 1, null, Set.of());
        List<String> keys = plan.steps().stream().map(CraftStep::itemKey).toList();
        assertTrue(keys.containsAll(List.of(
                "FM_FAST_CORE",
                "FM_FAST_ENHANCED_CRAFTING_TABLE",
                "FM_FAST_ENHANCED_CRAFTING_TABLE_BEDROCK",
                "SMALL_CAPACITOR",
                "REDSTONE_ALLOY",
                "ELECTRIC_MOTOR",
                "HEATING_COIL"
        )));
        assertTrue(keys.indexOf("FM_FAST_CORE") < keys.indexOf("FM_FAST_ENHANCED_CRAFTING_TABLE"));
        assertTrue(keys.indexOf("FM_FAST_ENHANCED_CRAFTING_TABLE") < keys.indexOf("FM_FAST_ENHANCED_CRAFTING_TABLE_BEDROCK"));
    }

    @Test
    void fnAmplificationsMachinesPowerGenAndStaffsBreakDownCleanly() {
        PlanResult compPlan = CraftPlanner.plan(index, "FN_FAL_COMPRESSOR_3", 1, null, Set.of());
        List<String> keys = compPlan.steps().stream().map(CraftStep::itemKey).toList();
        assertTrue(keys.containsAll(List.of(
                "FN_MACHINERY_COMPRESSOR_PART",
                "FN_MACHINERY_GEAR_PART",
                "FN_MACHINERY_BASIC_MACHINE_BLOCK",
                "FN_MACHINERY_HIGHTECH_MACHINE_BLOCK",
                "FN_FAL_COMPRESSOR_1",
                "FN_FAL_COMPRESSOR_2",
                "FN_FAL_COMPRESSOR_3"
        )));
        assertTrue(keys.indexOf("FN_MACHINERY_COMPRESSOR_PART") < keys.indexOf("FN_FAL_COMPRESSOR_1"));
        assertTrue(keys.indexOf("FN_FAL_COMPRESSOR_1") < keys.indexOf("FN_FAL_COMPRESSOR_2"));
        assertTrue(keys.indexOf("FN_FAL_COMPRESSOR_2") < keys.indexOf("FN_FAL_COMPRESSOR_3"));

        PlanResult powerPlan = CraftPlanner.plan(index, "FN_POWER_XPANSION_POWER_R1", 1, null, Set.of());
        assertTrue(powerPlan.steps().stream().anyMatch(s -> "FN_POWER_XPANSION_POWER_R1".equals(s.itemKey())
                && "FN_ASSEMBLY_STATION".equals(s.recipeType())));

        assertNotEquals("FN_ELECTRIC_INGOT_CONDENSER",
                CraftPlanner.selectPrimaryRecipe(index, "GOLD_24K", false).recipeType());
        assertNotEquals("FN_ELECTRIC_COMPRESSOR",
                CraftPlanner.selectPrimaryRecipe(index, "REINFORCED_PLATE", false).recipeType());
        assertNotEquals("FN_ELECTRIC_RECYCLER",
                CraftPlanner.selectPrimaryRecipe(index, "URANIUM", false).recipeType());
        assertNotEquals("FN_ELECTRIC_DOWNGRADER",
                CraftPlanner.selectPrimaryRecipe(index, "FREEZER", false).recipeType());
        assertNull(CraftPlanner.selectPrimaryRecipe(index, "FN_METAL_SCRAPS", false));
    }

    @Test
    void slimeFrameFoundryAlloyPlatesAndGeneratorsBreakDownCleanly() {
        PlanResult gravPlan = CraftPlanner.plan(index, "WF_GRAVITECH_ENERCELL", 1, null, Set.of());
        List<String> keys = gravPlan.steps().stream().map(CraftStep::itemKey).toList();
        assertTrue(keys.containsAll(List.of(
                "WF_PYROTIC_ALLOY",
                "WF_PYROTIC_ALLOY_PLATE",
                "WF_CONDENSED_PLATE",
                "WF_PRISMATIC_ENERGIZED_CORE",
                "WF_GRAVITECH_ENERCELL"
        )));
        assertTrue(keys.indexOf("WF_PYROTIC_ALLOY") < keys.indexOf("WF_PYROTIC_ALLOY_PLATE"));
        assertTrue(keys.indexOf("WF_PYROTIC_ALLOY_PLATE") < keys.indexOf("WF_CONDENSED_PLATE"));
        assertTrue(keys.indexOf("WF_CONDENSED_PLATE") < keys.indexOf("WF_PRISMATIC_ENERGIZED_CORE"));
        assertTrue(keys.indexOf("WF_PRISMATIC_ENERGIZED_CORE") < keys.indexOf("WF_GRAVITECH_ENERCELL"));

        PlanResult astralPlan = CraftPlanner.plan(index, "WF_ASTRAL_PRIME_GEN", 1, null, Set.of());
        assertTrue(astralPlan.rawMaterials().stream().anyMatch(r -> "WF_ASTRAL_PRIME_GEN_CORE".equals(r.key())));
        assertFalse(astralPlan.steps().stream().anyMatch(s -> "WF_ASTRAL_PRIME_GEN_CORE".equals(s.itemKey())));

        assertNotEquals("WF_RELIC_REWARD",
                CraftPlanner.selectPrimaryRecipe(index, "REINFORCED_ALLOY_INGOT", false).recipeType());
        assertNotEquals("WF_RELIC_REWARD",
                CraftPlanner.selectPrimaryRecipe(index, "GOLD_24K", false).recipeType());
        assertNotEquals("WF_SULFATE_PRODUCER",
                CraftPlanner.selectPrimaryRecipe(index, "SULFATE", false).recipeType());
        assertNull(CraftPlanner.selectPrimaryRecipe(index, "IRON_DUST", false));
    }

    @Test
    void flowerPowerCharmsAndTomeBreakDownCleanly() {
        PlanResult charmPlan = CraftPlanner.plan(index, "MOVEMENT_SPEED_CHARM", 1, null, Set.of());
        List<String> keys = charmPlan.steps().stream().map(CraftStep::itemKey).toList();
        assertTrue(keys.containsAll(List.of(
                "GLISTENING_POPPY",
                "RED_CRYSTAL",
                "TALISMAN_TRAVELLER",
                "MOVEMENT_SPEED_CHARM"
        )));
        assertTrue(keys.indexOf("GLISTENING_POPPY") < keys.indexOf("RED_CRYSTAL"));
        assertTrue(keys.indexOf("RED_CRYSTAL") < keys.indexOf("MOVEMENT_SPEED_CHARM"));

        RawMaterial cream = charmPlan.rawMaterials().stream()
                .filter(r -> "MAGIC_CREAM".equals(r.key()))
                .findFirst()
                .orElseThrow();
        assertEquals(2, cream.totalNeeded());

        RawMaterial swiftPotion = charmPlan.rawMaterials().stream()
                .filter(r -> "minecraft:potion#strong_swiftness".equals(r.key()))
                .findFirst()
                .orElseThrow();
        assertEquals("Potion of Swiftness II", swiftPotion.displayName());
        assertEquals(1, swiftPotion.totalNeeded());

        PlanResult tomePlan = CraftPlanner.plan(index, "EXPERIENCE_TOME", 1, null, Set.of());
        List<String> tomeKeys = tomePlan.steps().stream().map(CraftStep::itemKey).toList();
        assertTrue(tomeKeys.containsAll(List.of("FLASK_OF_KNOWLEDGE", "EXPERIENCE_CAULDRON", "ENCHANTMENT_RUNE", "EXPERIENCE_TOME")));
        assertTrue(tomeKeys.indexOf("EXPERIENCE_CAULDRON") < tomeKeys.indexOf("EXPERIENCE_TOME"));

        assertNull(CraftPlanner.selectPrimaryRecipe(index, "MAGIC_CREAM", false));
        assertEquals("FP_MAGIC_BASIN",
                CraftPlanner.selectPrimaryRecipe(index, "RED_CRYSTAL", false).recipeType());
    }

    @Test
    void extraToolsMachinesBreakDownAndNeverHijackCoreResources() {
        PlanResult compPlan = CraftPlanner.plan(index, "ELECTRIC_COMPOSTER_2", 1, null, Set.of());
        List<String> compKeys = compPlan.steps().stream().map(CraftStep::itemKey).toList();
        assertTrue(compKeys.containsAll(List.of("COMPOSTER", "ELECTRIC_COMPOSTER", "ELECTRIC_COMPOSTER_2")));
        assertTrue(compKeys.indexOf("COMPOSTER") < compKeys.indexOf("ELECTRIC_COMPOSTER"));
        assertTrue(compKeys.indexOf("ELECTRIC_COMPOSTER") < compKeys.indexOf("ELECTRIC_COMPOSTER_2"));

        PlanResult cobblePlan = CraftPlanner.plan(index, "COBBLESTONE_GENERATOR", 1, null, Set.of());
        CraftStep minerStep = cobblePlan.steps().stream()
                .filter(s -> "PROGRAMMABLE_ANDROID_MINER".equals(s.itemKey()))
                .findFirst()
                .orElseThrow();
        assertEquals(4, minerStep.totalDemand());
        List<String> cobbleKeys = cobblePlan.steps().stream().map(CraftStep::itemKey).toList();
        assertTrue(cobbleKeys.containsAll(List.of("BLISTERING_INGOT_3", "BIG_CAPACITOR", "COBBLESTONE_GENERATOR")));

        assertNotEquals("ET_VAPORIZER", CraftPlanner.selectPrimaryRecipe(index, "SULFATE", false).recipeType());
        assertNull(CraftPlanner.selectPrimaryRecipe(index, "SALT", false));
        assertNull(CraftPlanner.selectPrimaryRecipe(index, "GOLD_DUST", false));
    }

    @Test
    void extraGearSwordsAndArmorBreakDownCleanly() {
        PlanResult swordPlan = CraftPlanner.plan(index, "REINFORCED_SWORD", 1, null, Set.of());
        List<String> keys = swordPlan.steps().stream().map(CraftStep::itemKey).toList();
        assertTrue(keys.containsAll(List.of(
                "DAMASCUS_STEEL_INGOT",
                "HARDENED_METAL_INGOT",
                "REINFORCED_ALLOY_INGOT",
                "REINFORCED_SWORD"
        )));
        assertTrue(keys.indexOf("DAMASCUS_STEEL_INGOT") < keys.indexOf("REINFORCED_ALLOY_INGOT"));
        assertTrue(keys.indexOf("REINFORCED_ALLOY_INGOT") < keys.indexOf("REINFORCED_SWORD"));
        CraftStep alloyStep = swordPlan.steps().stream()
                .filter(s -> "REINFORCED_ALLOY_INGOT".equals(s.itemKey()))
                .findFirst()
                .orElseThrow();
        assertEquals(2, alloyStep.totalDemand());

        PlanResult chestPlan = CraftPlanner.plan(index, "COBALT_CHESTPLATE", 1, null, Set.of());
        CraftStep cobaltStep = chestPlan.steps().stream()
                .filter(s -> "COBALT_INGOT".equals(s.itemKey()))
                .findFirst()
                .orElseThrow();
        assertEquals(8, cobaltStep.totalDemand());
        List<String> chestKeys = chestPlan.steps().stream().map(CraftStep::itemKey).toList();
        assertTrue(chestKeys.indexOf("COBALT_INGOT") < chestKeys.indexOf("COBALT_CHESTPLATE"));
        CraftStep chestSelf = chestPlan.steps().stream()
                .filter(s -> "COBALT_CHESTPLATE".equals(s.itemKey()))
                .findFirst()
                .orElseThrow();
        assertEquals("ARMOR_FORGE", chestSelf.recipeType());
    }

    @Test
    void talismanOfTheWiseExpandsFilledAndEmptyFlaskOfKnowledge() {
        PlanResult wisePlan = CraftPlanner.plan(index, "TALISMAN_WISE", 1, null, Set.of());
        assertTrue(wisePlan.rawMaterials().stream().noneMatch(r -> "FILLED_FLASK_OF_KNOWLEDGE".equals(r.key())));
        assertTrue(wisePlan.rawMaterials().stream().noneMatch(r -> "FLASK_OF_KNOWLEDGE".equals(r.key())));

        CraftStep flaskStep = wisePlan.steps().stream()
                .filter(s -> "FLASK_OF_KNOWLEDGE".equals(s.itemKey()))
                .findFirst()
                .orElseThrow();
        assertEquals("MAGIC_WORKBENCH", flaskStep.recipeType());
        assertEquals(8, flaskStep.totalDemand());
        assertEquals(1, flaskStep.batches());

        CraftStep filledStep = wisePlan.steps().stream()
                .filter(s -> "FILLED_FLASK_OF_KNOWLEDGE".equals(s.itemKey()))
                .findFirst()
                .orElseThrow();
        assertEquals("INTERACT", filledStep.recipeType());
        assertEquals(8, filledStep.totalDemand());

        List<String> keys = wisePlan.steps().stream().map(CraftStep::itemKey).toList();
        assertTrue(keys.indexOf("MAGIC_LUMP_2") < keys.indexOf("FLASK_OF_KNOWLEDGE"));
        assertTrue(keys.indexOf("FLASK_OF_KNOWLEDGE") < keys.indexOf("FILLED_FLASK_OF_KNOWLEDGE"));
        assertTrue(keys.indexOf("FILLED_FLASK_OF_KNOWLEDGE") < keys.indexOf("MAGICAL_GLASS"));
        assertTrue(keys.indexOf("MAGICAL_GLASS") < keys.indexOf("TALISMAN_WISE"));

        var primary = CraftPlanner.selectPrimaryRecipe(index, "FILLED_FLASK_OF_KNOWLEDGE", false);
        assertNotNull(primary);
        assertEquals("INTERACT", primary.recipeType());
    }

    @Test
    void carbonAlternativeRecipesSwitchRawMaterialsFromCoalToDiamondSafely() {
        List<SlimefunData.RecipeDef> alts = CraftPlanner.alternativeRecipesFor(
                index, "CARBON", false, Set.of(), Map.of());
        assertTrue(alts.size() >= 3, "Expected Coal, Diamond (Grind Stone), and Coal Block alternatives for CARBON: " + alts);
        assertEquals("item:CARBON", alts.get(0).id());
        assertTrue(alts.stream().anyMatch(r -> "builtin:GRIND_STONE:22".equals(r.id())),
                "Grind Stone diamond -> 4 Carbon alternative must be offered");
        // Compressed Carbon is made from Carbon by default, but the user may still choose to crush it back
        assertTrue(alts.stream().anyMatch(r -> "builtin:ORE_CRUSHER:16".equals(r.id())),
                "Compressed Carbon -> Carbon recipe must be offered");

        // When Compressed Carbon is marked Auto-Produced, grinding it back to Carbon becomes non-cyclic and valid
        List<SlimefunData.RecipeDef> altsWithAutoCc = CraftPlanner.alternativeRecipesFor(
                index, "CARBON", false, Set.of("COMPRESSED_CARBON"), Map.of());
        assertTrue(altsWithAutoCc.stream().anyMatch(r -> "builtin:ORE_CRUSHER:16".equals(r.id())),
                "Compressed Carbon -> Carbon should be valid when COMPRESSED_CARBON is automated");

        // Selecting Grind Stone diamond recipe for CARBON in Reinforced Alloy x16 -> 32 diamonds instead of 1024 coal
        PlanResult diamondPlan = CraftPlanner.planMulti(
                index,
                Map.of("REINFORCED_ALLOY_INGOT", 16),
                null,
                Set.of(),
                Set.of(),
                true,
                Map.of("CARBON", "builtin:GRIND_STONE:22")
        );
        CraftStep carbon = diamondPlan.steps().stream()
                .filter(s -> "CARBON".equals(s.itemKey()))
                .findFirst()
                .orElseThrow();
        assertEquals("builtin:GRIND_STONE:22", carbon.recipe().id());
        assertEquals(32, carbon.batches());
        assertEquals(128, carbon.produced());
        assertTrue(diamondPlan.rawMaterials().stream().noneMatch(r -> "minecraft:coal".equals(r.key())));
        RawMaterial diamond = diamondPlan.rawMaterials().stream()
                .filter(r -> "minecraft:diamond".equals(r.key()))
                .findFirst()
                .orElseThrow();
        assertEquals(32, diamond.totalNeeded());

        // The user's pick is kept; Compressed Carbon then stops depending on Carbon instead of looping
        PlanResult cycleFallback = CraftPlanner.planMulti(
                index,
                Map.of("CARBON", 4),
                null,
                Set.of(),
                Set.of(),
                true,
                Map.of("CARBON", "builtin:ORE_CRUSHER:16")
        );
        CraftStep safeCarbon = cycleFallback.steps().stream()
                .filter(s -> "CARBON".equals(s.itemKey()))
                .findFirst()
                .orElseThrow();
        assertEquals("builtin:ORE_CRUSHER:16", safeCarbon.recipe().id());
        assertTrue(cycleFallback.rawMaterials().stream().noneMatch(r -> "CARBON".equals(r.key())));
    }

    /** Lump I dari mesin penghasil Lump III: digiling ke Lump II, lalu ke Lump I. */
    @Test
    void vanillaItemsUseSlimefunMachinesOnlyWhenPicked() {
        var cfg = new id.arunika.sfrecipes.config.ViewerConfig();
        id.arunika.sfrecipes.data.PlannerState.setTarget(cfg, "minecraft:sand", 64, false);
        var sand = pick("minecraft:sand", "ORE_CRUSHER", "minecraft:gravel");
        var gravel = pick("minecraft:gravel", "GRIND_STONE", "minecraft:cobblestone");
        cfg.preferredRecipes = new java.util.LinkedHashMap<>(Map.of("minecraft:sand", sand.id()));

        // sand from gravel; gravel itself stays raw until it is picked too
        var pref = id.arunika.sfrecipes.data.PlannerState.plannerRecipesMap(index, cfg);
        var one = CraftPlanner.planMulti(index, Map.of("minecraft:sand", 64), null, Set.of(), Set.of(), true, pref);
        assertEquals(List.of("minecraft:sand"), one.steps().stream().map(s -> s.itemKey()).toList());
        assertEquals(List.of("minecraft:gravel"), one.rawMaterials().stream().map(r -> r.key()).toList());
        cfg.preferredRecipes.put("minecraft:gravel", gravel.id());
        pref = id.arunika.sfrecipes.data.PlannerState.plannerRecipesMap(index, cfg);
        var two = CraftPlanner.planMulti(index, Map.of("minecraft:sand", 64), null, Set.of(), Set.of(), true, pref);
        assertEquals(List.of("minecraft:gravel", "minecraft:sand"), two.steps().stream().map(s -> s.itemKey()).toList());
        assertEquals(List.of("minecraft:cobblestone"), two.rawMaterials().stream().map(r -> r.key()).toList());
        // marked as auto-produced: raw again
        var auto = CraftPlanner.planMulti(index, Map.of("minecraft:sand", 64), null, Set.of(), Set.of("minecraft:gravel"), true, pref);
        assertEquals(1, auto.steps().size());

        // AutoMake and the switched-off setting ignore vanilla picks
        assertTrue(id.arunika.sfrecipes.data.PlannerState.slimefunRecipesMap(cfg).isEmpty());
        cfg.plannerVanillaRecipes = false;
        assertTrue(id.arunika.sfrecipes.data.PlannerState.plannerRecipesMap(index, cfg).isEmpty());

        // a vanilla target without a pick starts with a machine recipe
        cfg.plannerVanillaRecipes = true;
        cfg.preferredRecipes.clear();
        assertTrue(id.arunika.sfrecipes.data.PlannerState.plannerRecipesMap(index, cfg).containsKey("minecraft:sand"));
    }

    @Test
    void vanillaPicksNeverLoopOrUseGenerators() {
        var seen = new java.util.TreeSet<String>();
        for (var e : index.searchCatalog("", "vanilla")) {
            for (var r : CraftPlanner.alternativeRecipesFor(index, e.key(), false, Set.of(), Map.of())) {
                seen.add(r.recipeType());
                var plan = CraftPlanner.planMulti(index, Map.of(e.key(), 64), null, Set.of(), Set.of(), true, Map.of(e.key(), r.id()));
                assertTrue(plan.steps().stream().anyMatch(s -> s.itemKey().equals(e.key()) && s.recipe() == r), e.key() + " " + r.id());
            }
        }
        System.out.println("[vanilla-machines] " + seen);
        assertTrue(seen.contains("ORE_CRUSHER") && seen.contains("ET_PULVERIZER"));
        assertTrue(java.util.Collections.disjoint(seen, Set.of("SMG_MATERIAL_GENERATOR", "SUPREME_QUARRY", "IE_QUARRY",
                "GOLD_PAN", "ET_HAMMER", "IE_STONEWORKS_FACTORY", "CLT_PLANT_HARVEST")));
    }

    private static SlimefunData.RecipeDef pick(String key, String machine, String input) {
        return CraftPlanner.selectableRecipesFor(index, key, false, Set.of()).stream()
                .filter(r -> r.recipeType().equals(machine)
                        && r.grid().stream().anyMatch(s -> s != null && input.equals(s.id()))).findFirst().orElseThrow();
    }

    @Test
    void lumpOneCanBeGroundDownFromLumpThree() {
        String grindTwo = "builtin:GRIND_STONE:18";
        var alts = CraftPlanner.alternativeRecipesFor(index, "MAGIC_LUMP_1", true, Set.of(), Map.of());
        assertEquals("item:MAGIC_LUMP_1", alts.get(0).id());
        assertTrue(alts.stream().anyMatch(r -> grindTwo.equals(r.id())), "Lump II -> Lump I harus ditawarkan");

        for (Set<String> auto : List.of(Set.<String>of(), Set.of("MAGIC_LUMP_3"))) {
            PlanResult plan = CraftPlanner.planMulti(index, Map.of("MAGIC_LUMP_1", 64), null, Set.of(), auto, true,
                    Map.of("MAGIC_LUMP_1", grindTwo));
            assertEquals(List.of("MAGIC_LUMP_2", "MAGIC_LUMP_1"), plan.steps().stream().map(CraftStep::itemKey).toList());
            assertEquals("builtin:GRIND_STONE:19", plan.steps().get(0).recipe().id());
            assertEquals(1, plan.rawMaterials().size());
            assertEquals("MAGIC_LUMP_3", plan.rawMaterials().get(0).key());
            assertEquals(4, plan.rawMaterials().get(0).totalNeeded());
        }

        // Dua pilihan yang saling berputar tidak boleh ditawarkan bersamaan
        assertTrue(CraftPlanner.alternativeRecipesFor(index, "MAGIC_LUMP_2", false, Set.of(), Map.of("MAGIC_LUMP_1", grindTwo))
                .stream().noneMatch(r -> "item:MAGIC_LUMP_2".equals(r.id())));
    }

    /** Kejadian nyata: sesudah NTW_CONTROLLER (target) jadi, checklist mengulang seluruh bahannya. */
    @Test
    void finishedTargetsDoNotRestartTheChecklist() {
        Map<String, Integer> targets = new java.util.LinkedHashMap<>();
        targets.put("NTW_CONTROLLER", 1);
        targets.put("NTW_MONITOR", 64);
        targets.put("NTW_BRIDGE", 64);
        targets.put("NTW_GRABBER", 64);
        targets.put("NTW_PUSHER", 64);
        targets.put("NTW_POWER_DISPLAY", 1);
        targets.put("NTW_CAPACITOR_4", 1);
        Map<String, Integer> stock = new java.util.HashMap<>();
        PlanResult plan = CraftPlanner.planMulti(index, targets, stock, Set.of(), Set.of());
        plan.rawMaterials().forEach(r -> stock.put(r.key(), r.totalNeeded()));
        int total = plan.steps().size();
        int before = Integer.MAX_VALUE;
        for (int done = 0; done <= total; done++) {
            plan = CraftPlanner.planMulti(index, targets, stock, Set.of(), Set.of());
            var pending = plan.steps().stream().filter(s -> s.toCraft() > 0).toList();
            assertTrue(pending.size() < before, "langkah tersisa naik sesudah " + done + ": " + before + " -> " + pending.size());
            assertTrue(plan.rawMaterials().stream().allMatch(r -> r.remaining() == 0), "bahan mentah mendadak kurang");
            before = pending.size();
            if (pending.isEmpty()) {
                break;
            }
            var step = pending.get(0);
            step.stepIngredients().forEach((k, v) -> stock.merge(k, -v, Integer::sum));
            stock.merge(step.itemKey(), step.produced(), Integer::sum);
        }
        assertEquals(0, before);
        targets.forEach((k, v) -> assertTrue(stock.get(k) >= v, k + ": " + stock.get(k)));
    }

    @Test
    void ownedTargetsCountTowardsTheTotalOnlyInAutoMode() {
        Map<String, Integer> targets = Map.of("NTW_MONITOR", 64);
        Map<String, Integer> stock = Map.of("NTW_MONITOR", 10);
        var auto = CraftPlanner.planMulti(index, targets, stock, Set.of(), Set.of());
        assertEquals(54, auto.steps().get(auto.steps().size() - 1).toCraft());
        var manual = CraftPlanner.planMulti(index, targets, stock, Set.of(), Set.of(), false);
        assertEquals(64, manual.steps().get(manual.steps().size() - 1).toCraft());
    }
}
