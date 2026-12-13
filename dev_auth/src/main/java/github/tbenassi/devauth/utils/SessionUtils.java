package github.tbenassi.devauth.utils;

import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.services.FriendsService;
import com.mojang.authlib.services.MinecraftServicesDiscoveryService;

import static github.tbenassi.devauth.DevAuth.LOGGER;
import github.tbenassi.devauth.mixin.MinecraftClientAccessor;
import github.tbenassi.devauth.mixin.ReportingContextAccessor;
import github.tbenassi.devauth.mixin.SplashManagerAccessor;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.screens.social.PlayerSocialManager;
import net.minecraft.client.gui.screens.social.RemoteFriendListUpdateHandler;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import net.minecraft.client.multiplayer.chat.report.ReportingContext;
import net.minecraft.util.Util;

import java.util.concurrent.CompletableFuture;

public final class SessionUtils {
    // The access token used for offline sessions
    public static final String OFFLINE_TOKEN = "invalidtoken";

    /**
     * Returns the current Minecraft session.
     *
     * @return current Minecraft session instance
     */
    public static User getSession()
    {
        return Minecraft.getInstance().getUser();
    }

    /**
     * Replaces the Minecraft session instance.
     *
     * @param session new Minecraft session
     */
    public static void setSession(User session)
    {
        final Minecraft client = Minecraft.getInstance();

        // Use an accessor mixin to update the 'private final' Minecraft session
        ((MinecraftClientAccessor) client).setUser(session);
        ((SplashManagerAccessor) client.gui.splashManager()).setUser(session);

        // Re-create the game profile future
        ((MinecraftClientAccessor) client).setProfileFuture(
                CompletableFuture.supplyAsync(() -> client.services().sessionService().fetchProfile(session.getProfileId(), true),
                        Util.nonCriticalIoPool()));

        // Re-create the user API service (ignore offline session)
        final boolean isOffline = OFFLINE_TOKEN.equals(session.getAccessToken());
        MinecraftServicesDiscoveryService discovery = getDiscoveryService();
        UserApiService userApiService = UserApiService.OFFLINE;
        if (!isOffline) {
            userApiService = discovery.createUserApiService(session.getAccessToken());
        }
        ((MinecraftClientAccessor) client).setUserApiService(userApiService);

        // Re-create the social interactions manager, but only for a real account:
        // its friends service needs a valid token to poll.
        if (!isOffline) {
            FriendsService friendsService = discovery.createFriendsService(session.getAccessToken());
            ((MinecraftClientAccessor) client).setPlayerSocialManager(
                    new PlayerSocialManager(client, userApiService, friendsService,
                            new RemoteFriendListUpdateHandler(friendsService, client))
            );
        }

        // Re-create the profile keys
        ((MinecraftClientAccessor) client).setProfileKeyPairManager(
                ProfileKeyPairManager.create(userApiService, session, client.gameDirectory.toPath())
        );

        // Re-create the abuse report context
        ((MinecraftClientAccessor) client).setReportingContext(
                ReportingContext.create(
                        ((ReportingContextAccessor) (Object) client.getReportingContext()).getEnvironment(),
                        userApiService
                )
        );

        LOGGER.info(
                "Minecraft session for {} (uuid={}) has been applied", session.getName(), session.getProfileId()
        );
    }

    /**
     * Returns a discovery service that can mint API services for any access token.
     *
     * @return Minecraft services discovery service instance
     */
    public static MinecraftServicesDiscoveryService getDiscoveryService()
    {
        Minecraft client = Minecraft.getInstance();
        return MinecraftServicesDiscoveryService.create(
                client.getProxy(), true, SharedConstants.getCurrentVersion().id()
        );
    }
}
