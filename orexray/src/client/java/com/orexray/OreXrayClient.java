package com.orexray;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class OreXrayClient implements ClientModInitializer {
    private static final int RADIUS = 32;      // радиус поиска в блоках
    private static final int MAX_BOXES = 500;  // сколько ближайших блоков подсвечивать

    private record Ore(BlockPos pos, int color) {}

    private List<Ore> found = List.of();
    private boolean enabled = false;
    private int timer = 0;

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath("orexray", "main"));
        KeyMapping toggle = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.orexray.toggle", InputConstants.Type.KEYBOARD, InputConstants.KEY_K, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggle.consumeClick()) {
                enabled = !enabled;
                timer = 0;
                if (client.player != null) {
                    client.player.sendOverlayMessage(Component.literal(
                            enabled ? "Подсветка руды: ВКЛ" : "Подсветка руды: ВЫКЛ"));
                }
            }
            if (!enabled || client.level == null || client.player == null) {
                found = List.of();
                return;
            }
            if (timer-- <= 0) {
                timer = 20; // пересканировать раз в секунду
                scan(client);
            }
        });

        LevelRenderEvents.BEFORE_GIZMOS.register(context -> {
            for (Ore ore : found) {
                Gizmos.cuboid(new AABB(ore.pos()), GizmoStyle.stroke(ore.color(), 2.0f))
                        .setAlwaysOnTop();
            }
        });
    }

    private void scan(Minecraft client) {
        BlockPos center = client.player.blockPosition();
        List<Ore> result = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(
                center.offset(-RADIUS, -RADIUS, -RADIUS),
                center.offset(RADIUS, RADIUS, RADIUS))) {
            int color = colorOf(client.level.getBlockState(pos));
            if (color != 0) result.add(new Ore(pos.immutable(), color));
        }
        result.sort(Comparator.comparingDouble(o -> o.pos().distSqr(center)));
        found = List.copyOf(result.subList(0, Math.min(result.size(), MAX_BOXES)));
    }

    // Цвет в формате 0xAARRGGBB, 0 = не подсвечивать
    private static int colorOf(BlockState s) {
        if (s.isAir()) return 0;
        if (s.is(BlockTags.DIAMOND_ORES)) return 0xFF00FFFF;
        if (s.is(Blocks.ANCIENT_DEBRIS))  return 0xFFFF00FF;
        if (s.is(BlockTags.EMERALD_ORES)) return 0xFF00FF44;
        if (s.is(BlockTags.GOLD_ORES))    return 0xFFFFD700;
        if (s.is(BlockTags.IRON_ORES))    return 0xFFE0A080;
        if (s.is(BlockTags.REDSTONE_ORES)) return 0xFFFF2020;
        if (s.is(BlockTags.LAPIS_ORES))   return 0xFF2050FF;
        // Хотите уголь и медь - уберите // в начале строк:
        // if (s.is(BlockTags.COAL_ORES))   return 0xFF555555;
        // if (s.is(BlockTags.COPPER_ORES)) return 0xFFFF8040;
        return 0;
    }
}
