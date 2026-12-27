package dev.titan.client;

import org.junit.Test;
import static org.junit.Assert.*;

public class ShaderPacksTest {
    public interface TestApi {
        static TestApi getInstance() { return PACK; }
        boolean isShaderPackInUse();
    }

    private static final class Toggle implements TestApi {
        boolean enabled;
        public boolean isShaderPackInUse() { return enabled; }
    }
    private static final Toggle PACK=new Toggle();

    @Test public void noShaderLoaderKeepsVanillaEffects() {
        assertFalse(ShaderPacks.find("missing.loader.IrisApi").active());
    }

    @Test public void switchingPacksDoesNotRequireRebuildingTheRenderer() {
        var loader=ShaderPacks.find("missing.loader.IrisApi",TestApi.class.getName());
        assertFalse(loader.active());
        PACK.enabled=true;
        assertTrue(loader.active());
        PACK.enabled=false;
        assertFalse(loader.active());
    }
}
