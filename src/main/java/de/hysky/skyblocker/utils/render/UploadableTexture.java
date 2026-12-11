package de.hysky.skyblocker.utils.render;

import java.util.function.Supplier;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

/**
 * A texture drawn on the CPU and uploaded on demand, registered with the texture manager under an id.
 *
 * <p>Replaces {@code DynamicTexture}, which 26.4 removed. Set up the same way as vanilla's
 * {@code MapTextureManager.MapInstance}.
 */
public final class UploadableTexture implements AutoCloseable {
	private final Identifier id;
	private final NativeImage pixels;
	private final TextureResources resources;

	/**
	 * Creates the texture and registers it under {@code id}. Must be called on the render thread.
	 */
	public UploadableTexture(Identifier id, Supplier<String> label, int width, int height, GpuSampler sampler) {
		GpuDevice device = RenderSystem.getDevice();
		GpuTexture texture = device.createTexture(label, GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_COPY_DST, GpuFormat.RGBA8_UNORM, width, height, 1, 1);

		this.id = id;
		this.pixels = new NativeImage(width, height, true);
		this.resources = new TextureResources(texture, device.createTextureView(texture), sampler);
		Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(this.resources));
	}

	public NativeImage getPixels() {
		return this.pixels;
	}

	/**
	 * Copies the pixels to the GPU texture. Must be called on the render thread.
	 */
	public void upload() {
		this.pixels.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), this.resources.texture());
	}

	/**
	 * Unregisters the texture and frees both the pixels and the GPU texture.
	 */
	@Override
	public void close() {
		Minecraft.getInstance().getTextureManager().release(this.id);
		this.resources.close();
		this.pixels.close();
	}
}
