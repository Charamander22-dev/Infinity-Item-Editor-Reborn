package infinityitemeditor.players;

import org.jspecify.annotations.Nullable;

/**
 * The JSON shape of a player info file:
 * {@code {"nameplate": "&6Builder", "cape": "mycape.png"}}. The cape is a PNG in
 * infinityitemeditor-data/capes, or a texture id such as {@code "minecraft:textures/entity/..."}.
 */
public class PlayerInfoResponse {
    private @Nullable String nameplate;
    private @Nullable String cape;

    public @Nullable String getNameplate() {
        return nameplate;
    }

    public void setNameplate(@Nullable String nameplate) {
        this.nameplate = nameplate;
    }

    public @Nullable String getCape() {
        return cape;
    }

    public void setCape(@Nullable String cape) {
        this.cape = cape;
    }
}
