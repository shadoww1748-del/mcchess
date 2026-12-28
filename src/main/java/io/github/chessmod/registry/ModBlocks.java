package io.github.chessmod.registry;

import io.github.chessmod.ChessMod;
import io.github.chessmod.block.ChessTableBlock;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

public final class ModBlocks {
	private static final ResourceKey<Block> TABLE_KEY =
			ResourceKey.create(Registries.BLOCK, ChessMod.id("chess_table"));

	public static final Block CHESS_TABLE = new ChessTableBlock(BlockBehaviour.Properties.of()
			.setId(TABLE_KEY)
			.strength(2.5f, 1200f)
			.sound(SoundType.WOOD));

	private ModBlocks() {
	}

	public static void register() {
		Registry.register(BuiltInRegistries.BLOCK, TABLE_KEY, CHESS_TABLE);
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, TABLE_KEY.identifier());
		BlockItem item = new BlockItem(CHESS_TABLE, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix());
		Registry.register(BuiltInRegistries.ITEM, itemKey, item);
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.BUILDING_BLOCKS).register(group -> group.accept(item));
	}
}
