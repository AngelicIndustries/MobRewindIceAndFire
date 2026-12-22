package industries.angelic.mobrewindiceandfire.client;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import net.minecraft.util.MathHelper;

import com.github.alexthe666.citadel.client.model.AdvancedModelBox;
import com.github.alexthe666.citadel.client.model.TabulaModel;
import com.github.alexthe666.citadel.client.model.TabulaModelHandler;
import com.github.alexthe666.citadel.client.model.container.TabulaModelContainer;

import industries.angelic.depensurer.api.DepEnsurerAPI;
import industries.angelic.mobrewindiceandfire.CommonProxy;

abstract class TabulaPoses extends TabulaModel {

    private final String prefix;

    TabulaPoses(String path, String base) {
        super(load(path + base));
        prefix = path;
    }

    @SuppressWarnings("deprecation")
    private static TabulaModelContainer load(String name) {
        String path = "assets/iceandfire/models/tabula/" + name + ".tbl";
        try (InputStream source = DepEnsurerAPI.open(CommonProxy.ID, "dragons", path)) {
            if (source == null) throw new IOException("Missing " + path);
            try (ZipInputStream zip = new ZipInputStream(source)) {
                for (ZipEntry entry; (entry = zip.getNextEntry()) != null;) {
                    if ("model.json".equals(entry.getName())) return TabulaModelHandler.INSTANCE.loadTabulaModel(zip);
                }
            }
            throw new IOException("Missing model.json");
        } catch (IOException ex) {
            throw new IllegalStateException("Cannot read " + path, ex);
        }
    }

    final TabulaModel[] poses(String... names) {
        TabulaModel[] result = new TabulaModel[names.length];
        for (int i = 0; i < names.length; i++) result[i] = new TabulaModel(load(prefix + names[i]));
        return result;
    }

    final void blend(TabulaModel[] poses, float phase, float strength) {
        if (strength <= 0) return;
        int frame = (int) phase;
        float partial = phase - frame;
        TabulaModel a = poses[frame % poses.length], b = poses[(frame + 1) % poses.length];
        for (Map.Entry<String, AdvancedModelBox> entry : getCubes().entrySet()) {
            AdvancedModelBox bone = entry.getValue(), from = a.getCube(entry.getKey()), to = b.getCube(entry.getKey());
            if (from == null || to == null) continue;
            bone.rotationPointX += strength
                * (from.rotationPointX + partial * (to.rotationPointX - from.rotationPointX) - bone.rotationPointX);
            bone.rotationPointY += strength
                * (from.rotationPointY + partial * (to.rotationPointY - from.rotationPointY) - bone.rotationPointY);
            bone.rotationPointZ += strength
                * (from.rotationPointZ + partial * (to.rotationPointZ - from.rotationPointZ) - bone.rotationPointZ);
            bone.rotateAngleX += strength
                * delta(bone.rotateAngleX, from.rotateAngleX + partial * delta(from.rotateAngleX, to.rotateAngleX));
            bone.rotateAngleY += strength
                * delta(bone.rotateAngleY, from.rotateAngleY + partial * delta(from.rotateAngleY, to.rotateAngleY));
            bone.rotateAngleZ += strength
                * delta(bone.rotateAngleZ, from.rotateAngleZ + partial * delta(from.rotateAngleZ, to.rotateAngleZ));
        }
    }

    private static float delta(float a, float b) {
        float d = b - a;
        if (d > Math.PI || d < -Math.PI)
            return (float) Math.toRadians(MathHelper.wrapAngleTo180_double(Math.toDegrees(d)));
        return d;
    }
}
