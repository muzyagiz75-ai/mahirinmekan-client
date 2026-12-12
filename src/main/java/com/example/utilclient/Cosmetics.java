package com.example.utilclient;

import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Map;

/**
 * Lunar tarzı 3D kozmetikler (bandana, halo, taç, şapka, kulak, gözlük, kanat, kuyruk).
 * Seçim bir bit maskesidir; Client Ağı ile aynı modu kullanan diğer oyunculara da gösterilir.
 * Parçalar oyuncu başına ayrı model örneğiyle çizilir (animasyonlar oyuncular arasında karışmasın diye).
 */
public final class Cosmetics {
	public static final int COUNT = CosmeticData.ALL.length;
	private static final Identifier ATLAS = Identifier.of(UtilClient.MOD_ID, "textures/cosmetic/atlas.png");

	private Cosmetics() {
	}

	public static String name(int i) {
		return CosmeticData.ALL[Math.max(0, Math.min(COUNT - 1, i))].name;
	}

	public static int sanitize(int mask) {
		return mask & ((1 << COUNT) - 1);
	}

	public static boolean has(int mask, int i) {
		return (mask & (1 << i)) != 0;
	}

	public static void toggle(int i) {
		Config c = Config.get();
		c.cosMask = sanitize(c.cosMask ^ (1 << i));
		if (c.cosMask != 0) {
			c.cosEnabled = true;
		}
		Config.markDirty();
	}

	/** Yayınlanacak maske (modül kapalıysa 0). */
	public static int localMask() {
		Config c = Config.get();
		return c.cosEnabled ? sanitize(c.cosMask) : 0;
	}

	public static void init() {
		try {
			LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, ctx) -> {
				try {
					if (renderer instanceof PlayerEntityRenderer) {
						@SuppressWarnings("unchecked")
						FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> fc =
							(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel>) (Object) renderer;
						helper.register(new Layer(fc));
					}
				} catch (Throwable ignored) {
				}
			});
		} catch (Throwable ignored) {
		}
	}

	private static int maskFor(int entityId) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.world == null || mc.player == null) {
			return 0;
		}
		if (mc.player.getId() == entityId) {
			return localMask();
		}
		Config c = Config.get();
		if (!c.syncEnabled || !c.syncShow) {
			return 0;
		}
		Entity e = mc.world.getEntityById(entityId);
		if (e == null) {
			return 0;
		}
		int[] r = SyncService.get(e.getUuid());
		return r != null && r.length > 2 ? sanitize(r[2]) : 0;
	}

	// ------------------------------------------------------------ model örneği

	private static final class Inst {
		final CosmeticData.C def;
		final ModelPart root;
		final ModelPart[] parts;

		Inst(CosmeticData.C def) {
			this.def = def;
			ModelData md = new ModelData();
			ModelPartData rootData = md.getRoot();
			Map<String, ModelPartData> data = new HashMap<>();
			for (CosmeticData.P p : def.parts) {
				ModelPartData parent = p.parent == null ? rootData : data.get(p.parent);
				ModelPartBuilder b = ModelPartBuilder.create();
				for (float[] x : p.boxes) {
					b.uv((int) x[6], (int) x[7]).cuboid(x[0], x[1], x[2], x[3], x[4], x[5]);
				}
				data.put(p.name, parent.addChild(p.name, b,
					ModelTransform.of(p.piv[0], p.piv[1], p.piv[2], p.rot[0], p.rot[1], p.rot[2])));
			}
			this.root = TexturedModelData.of(md, 256, 256).createModel();
			Map<String, ModelPart> built = new HashMap<>();
			this.parts = new ModelPart[def.parts.length];
			for (int i = 0; i < def.parts.length; i++) {
				CosmeticData.P p = def.parts[i];
				ModelPart par = p.parent == null ? root : built.get(p.parent);
				ModelPart me = par.getChild(p.name);
				built.put(p.name, me);
				parts[i] = me;
			}
		}

		void animate(float t, float amp) {
			for (int i = 0; i < parts.length; i++) {
				CosmeticData.P p = def.parts[i];
				ModelPart m = parts[i];
				float rx = p.rot[0], ry = p.rot[1], rz = p.rot[2];
				switch (p.anim) {
					case 1, 2 -> {
						float ph = p.anim == 1 ? 0f : 1.7f;
						m.setAngles(rx + 0.3f * amp + 0.12f * (float) Math.sin(t * 2.4f + ph) + 0.1f * amp * (float) Math.sin(t * 9f + ph),
							0f, rz + (p.anim == 1 ? 1f : -1f) * (0.12f * (float) Math.sin(t * 2.0f + ph)));
					}
					case 3 -> {
						m.setOrigin(p.piv[0], p.piv[1] + 0.5f * (float) Math.sin(t * 2.0f), p.piv[2]);
						m.setAngles(0f, t * 0.9f, 0f);
					}
					case 4, 5 -> {
						float tw = (float) Math.pow(Math.max(0.0, Math.sin(t * 1.7f + (p.anim == 4 ? 0f : 1.3f))), 18.0);
						m.setAngles(rx, ry, rz + (p.anim == 4 ? -1f : 1f) * 0.22f * tw);
					}
					case 6, 7 -> {
						float sg = p.anim == 6 ? 1f : -1f;
						float flap = 0.16f * (float) Math.sin(t * 2.6f) + amp * 0.3f * (float) Math.sin(t * 10f);
						m.setAngles(rx, sg * (0.38f + flap), rz);
					}
					case 8, 9, 10 -> {
						int k = p.anim - 8;
						m.setAngles(rx + 0.07f * (float) Math.sin(t * 1.6f + k) + 0.15f * amp,
							(float) Math.sin(t * 2.0f - k * 0.8f) * (0.18f + 0.3f * amp), rz);
					}
					default -> {
					}
				}
			}
		}
	}

	private static final Map<Integer, Inst[]> PLAYERS = new HashMap<>();

	private static Inst get(int playerId, int cosIdx) {
		Inst[] arr = PLAYERS.get(playerId);
		if (arr == null) {
			if (PLAYERS.size() > 48) {
				PLAYERS.clear();
			}
			arr = new Inst[COUNT];
			PLAYERS.put(playerId, arr);
		}
		if (arr[cosIdx] == null) {
			arr[cosIdx] = new Inst(CosmeticData.ALL[cosIdx]);
		}
		return arr[cosIdx];
	}

	// ------------------------------------------------------------ çizim katmanı

	private static final class Layer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
		Layer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> ctx) {
			super(ctx);
		}

		@Override
		public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
						   PlayerEntityRenderState state, float yaw, float pitch) {
			try {
				if (state.invisible || state.spectator) {
					return;
				}
				int mask = maskFor(state.id);
				if (mask == 0) {
					return;
				}
				float t = (System.nanoTime() / 1_000_000L % 3_600_000L) / 1000.0f;
				float amp = Math.max(0f, Math.min(1f, state.limbSwingAmplitude));
				RenderLayer layer = RenderLayers.entityCutoutNoCull(ATLAS);
				ModelPart modelRoot = getContextModel().getRootPart();
				for (int i = 0; i < COUNT; i++) {
					if (!has(mask, i)) {
						continue;
					}
					Inst in = get(state.id, i);
					in.animate(t + i * 0.37f, amp);
					matrices.push();
					modelRoot.getChild(in.def.body ? "body" : "head").applyTransform(matrices);
					queue.submitModelPart(in.root, matrices, layer, in.def.glow ? 0xF000F0 : light,
						OverlayTexture.DEFAULT_UV, null);
					matrices.pop();
				}
			} catch (Throwable ignored) {
			}
		}
	}
}
