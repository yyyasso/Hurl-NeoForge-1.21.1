package net.yyasso.hurl;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.item.ClampedItemPropertyFunction;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.yyasso.hurl.mace.ThrownMace;
import net.yyasso.hurl.render.MaceEntityModel;
import net.yyasso.hurl.render.ThrownMaceRenderer;
import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraft.client.Minecraft;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Set;
import java.util.function.Supplier;

// The value here should match an entry in the META-INF/neoforge.mods.toml file
@Mod(Hurl.MODID)
public class Hurl {
    public static final String MODID = "hurl";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(BuiltInRegistries.ENTITY_TYPE, MODID);

    public static final Supplier<EntityType<ThrownMace>> MACE_ENTITY_TYPE =
            ENTITY_TYPES.register("mace", () -> EntityType.Builder.<ThrownMace>of(ThrownMace::new, MobCategory.MISC)
                    .sized(ThrownMace.MACE_WIDTH, ThrownMace.MACE_HEIGHT)
                    .eyeHeight(0.25F)
                    .clientTrackingRange(4)
                    .updateInterval(20)
                    .build("mace")
            );

    public static final ResourceKey<DamageType> FALLING_MACE_DAMAGE =
            ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(MODID, "falling_mace"));

    // Config variables
    // public static Set<Block> MACE_BREAKABLE_BLOCKS;


    public Hurl(IEventBus modEventBus, ModContainer modContainer) {
        modEventBus.addListener(this::commonSetup);
        NeoForge.EVENT_BUS.register(this);
        // modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        // modContainer.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);

        ENTITY_TYPES.register(modEventBus);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        // Some common setup code
        LOGGER.info("HELLO FROM HURL SETUP RAHHH");
        // MACE_BREAKABLE_BLOCKS = Config.getAllowedBlocks();
    }

    // You can use SubscribeEvent and let the Event Bus discover methods to call
    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {}

    // You can use EventBusSubscriber to automatically register all static methods in the class annotated with @SubscribeEvent
    @EventBusSubscriber(modid = Hurl.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    static class ClientModEvents {
        @SubscribeEvent
        static void onClientSetup(FMLClientSetupEvent event) {
            LOGGER.info("HURL CLIENT SETUP");
            EntityRenderers.register(MACE_ENTITY_TYPE.get(), ThrownMaceRenderer::new);

            ItemProperties.register(
                    Items.MACE,
                    ResourceLocation.fromNamespaceAndPath(Hurl.MODID, "using"),
                    (ClampedItemPropertyFunction)(
                            (
                                    stack,
                                    level,
                                    player,
                                    seed
                            ) -> player != null && player.isUsingItem() && player.getUseItem() == stack ? 1.0F : 0.0F
                    )
            );
        }
    }

    @EventBusSubscriber(modid = Hurl.MODID, bus = EventBusSubscriber.Bus.MOD)
    static class ModEventBusEvents {
        @SubscribeEvent
        static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
            event.registerLayerDefinition(MaceEntityModel.LAYER_LOCATION, MaceEntityModel::createBodyLayer);
        }
    }
}
