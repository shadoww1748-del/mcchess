package io.github.chessmod;

import io.github.chessmod.command.ChessCommands;
import io.github.chessmod.match.MatchManager;
import io.github.chessmod.network.ChessNetworking;
import io.github.chessmod.registry.ModBlocks;

import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ChessMod implements ModInitializer {
	public static final String MOD_ID = "mcchess";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		ModBlocks.register();
		ChessNetworking.register();
		MatchManager.register();
		ChessCommands.register();
	}
}
