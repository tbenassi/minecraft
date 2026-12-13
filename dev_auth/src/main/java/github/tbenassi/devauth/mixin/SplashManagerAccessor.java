package github.tbenassi.devauth.mixin;

import net.minecraft.client.User;
import net.minecraft.client.resources.SplashManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Provides the means to access protected members of the splash manager.
 */
@Mixin(SplashManager.class)
public interface SplashManagerAccessor
{
    /**
     * Sets the Minecraft session.
     *
     * @param user new Minecraft user
     */
    @Accessor
    @Mutable
    void setUser(User user);
}
