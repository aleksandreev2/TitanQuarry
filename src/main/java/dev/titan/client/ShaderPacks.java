package dev.titan.client;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;

/** Optional Iris API exposed by Oculus. Cache discovery, not the player's shader toggle. */
final class ShaderPacks {
    static final ShaderPacks CURRENT=find("net.irisshaders.iris.api.v0.IrisApi",
                                         "net.coderbot.iris.api.v0.IrisApi");

    private final Object api;
    private final Method query;
    private boolean failed;

    private ShaderPacks(Object api,Method query) {
        this.api=api;
        this.query=query;
    }

    static ShaderPacks find(String... names) {
        for (String name:names) {
            try {
                Class<?> type=Class.forName(name);
                return new ShaderPacks(type.getMethod("getInstance").invoke(null),
                                       type.getMethod("isShaderPackInUse"));
            } catch (ClassNotFoundException absent) {
                // Try the other API namespace. A plain Forge installation has neither.
            } catch (ReflectiveOperationException | LinkageError error) {
                LogUtils.getLogger().warn("Cannot access the Iris shader API",error);
            }
        }
        return new ShaderPacks(null,null);
    }

    boolean active() {
        if (api==null) return false;
        if (failed) return true;
        try {
            return (boolean)query.invoke(api);
        } catch (ReflectiveOperationException | LinkageError error) {
            failed=true;
            LogUtils.getLogger().warn("Cannot query shader state, disabling quarry light overlays",error);
            return true;
        }
    }
}
