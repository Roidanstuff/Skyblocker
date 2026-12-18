package de.hysky.skyblocker.skyblock.dungeon.preview;

import java.io.IOException;
import java.io.InputStream;
import java.io.ObjectInputStream;
import java.util.zip.InflaterInputStream;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

public class RoomStructureTest {
	@BeforeAll
	static void setup() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void templateHasRoomBlocks() throws IOException, ClassNotFoundException {
		int[] blocks;
		try (InputStream stream = RoomStructureTest.class.getResourceAsStream("/assets/skyblocker/dungeons/catacombs/1x1/double-diamond-3.skeleton");
			ObjectInputStream in = new ObjectInputStream(new InflaterInputStream(stream))) {
			blocks = (int[]) in.readObject();
		}

		StructureTemplate template = StructureTemplate.load(BuiltInRegistries.BLOCK, RoomStructure.getCompound(blocks));
		StructurePlaceSettings settings = new StructurePlaceSettings();

		// Every block of a room skeleton is solid, so an unreadable palette shows up as air.
		Assertions.assertTrue(template.filterBlocks(BlockPos.ZERO, settings, Blocks.AIR).isEmpty(), "The palette should not resolve to air");
		Assertions.assertFalse(template.filterBlocks(BlockPos.ZERO, settings, Blocks.STONE_BRICKS).isEmpty(), "The room should contain stone bricks");
	}
}
