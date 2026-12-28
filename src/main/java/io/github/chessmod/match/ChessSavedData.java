package io.github.chessmod.match;

import com.mojang.serialization.Codec;

import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.List;
import java.util.function.Supplier;

/** Незаконченные партии в файле мира: по строке на партию. */
final class ChessSavedData extends SavedData {
	private static final Codec<ChessSavedData> CODEC = Codec.STRING.listOf()
			.xmap(ChessSavedData::new, data -> data.source.get());

	static final SavedDataType<ChessSavedData> TYPE = new SavedDataType<>(
			"mcchess_matches", ChessSavedData::new, CODEC, null);

	private Supplier<List<String>> source;

	private ChessSavedData() {
		this(List.of());
	}

	private ChessSavedData(List<String> loaded) {
		source = () -> loaded;
	}

	List<String> loaded() {
		return source.get();
	}

	/** С этого момента при сохранении берутся актуальные партии. */
	void bind(Supplier<List<String>> live) {
		source = live;
	}
}
