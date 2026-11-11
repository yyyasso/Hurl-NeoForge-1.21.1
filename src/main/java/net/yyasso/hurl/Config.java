package net.yyasso.hurl;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.ModConfigSpec;

public class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.DoubleValue DENSITY_PENALTY_STRENGTH = BUILDER
            .comment("""
                    Controls how strong the throw speed penalties are for maces enchanted with density.\
                    
                    By default (1.0) the penalties work at 100% strength. Set to 0.0 to remove the penalties entirely.""")
            .defineInRange("density_penalty_strength", 1.0, 0.0, 1.0);

    //public static final ModConfigSpec.ConfigValue<List<? extends String>> MACE_BREAKABLE_BLOCK_TAGS = BUILDER
    //        .comment("\nA list of blocks that can be destroyed by a thrown mace smash.")
    //        .defineListAllowEmpty("blocks", List.of(), () -> "", Config::validateName);

    static final ModConfigSpec SPEC = BUILDER.build();
    //private static Set<Block> cachedBreakableBlocks = null;

    //public static Set<Block> getAllowedBlocks() {
    //        if (cachedBreakableBlocks == null) {
    //            cachedBreakableBlocks = MACE_BREAKABLE_BLOCK_TAGS.get().stream()
    //                    .map(ResourceLocation::tryParse)
    //                    .filter(loc -> loc != null && BuiltInRegistries.BLOCK.containsKey(loc))
    //                    .map(BuiltInRegistries.BLOCK::get)
    //                    .collect(Collectors.toSet());
    //        }
    //        return cachedBreakableBlocks;
    //    }

    //private static boolean validateName(final Object obj) {
    //    return obj instanceof String;
    //}
}
