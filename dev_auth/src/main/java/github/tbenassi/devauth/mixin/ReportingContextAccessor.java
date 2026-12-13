package github.tbenassi.devauth.mixin;

import net.minecraft.client.multiplayer.chat.report.ReportEnvironment;
import net.minecraft.client.multiplayer.chat.report.ReportingContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Provides the means to access protected members of the reporting context.
 */
@Mixin(ReportingContext.class)
public interface ReportingContextAccessor
{
    /**
     * Returns the report environment.
     *
     * @return environment
     */
    @Accessor
    ReportEnvironment getEnvironment();
}
