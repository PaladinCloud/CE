package com.tmobile.pacbot.azure.inventory.collector;

import com.microsoft.azure.PagedList;
import com.microsoft.azure.management.Azure;
import com.microsoft.azure.management.appservice.DefaultErrorResponseException;
import com.microsoft.azure.management.appservice.WebApp;
import com.tmobile.pacbot.azure.inventory.auth.AzureCredentialProvider;
import com.tmobile.pacbot.azure.inventory.util.ErrorManageUtil;
import com.tmobile.pacbot.azure.inventory.vo.AzureVH;
import com.tmobile.pacbot.azure.inventory.vo.SubscriptionVH;
import com.tmobile.pacbot.azure.inventory.vo.WebAppVH;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
public class WebAppInventoryCollector implements Collector {
    private static final Logger log = LoggerFactory.getLogger(WebAppInventoryCollector.class);
    @Autowired
    AzureCredentialProvider azureCredentialProvider;

    @Override
    public List<? extends AzureVH> collect() {
        throw new UnsupportedOperationException();
    }

    public List<WebAppVH> collect(SubscriptionVH subscription) {
        List<WebAppVH> webAppList = new ArrayList<>();
        Azure azure = azureCredentialProvider.getClient(subscription.getTenant(), subscription.getSubscriptionId());
        PagedList<WebApp> webApps = azure.webApps().list();
        for (WebApp webApp : webApps) {
            WebAppVH webAppVH = new WebAppVH();
            try {
                webAppVH.setRemoteDebuggingEnabled(webApp.remoteDebuggingEnabled());
                webAppVH.setHostNames(webApp.hostNames());
                webAppVH.setHttp20Enabled(webApp.http20Enabled());
                webAppVH.setResourceGroupName(webApp.resourceGroupName());
                webAppVH.setSubscription(subscription.getSubscriptionId());
                webAppVH.setSubscriptionName(subscription.getSubscriptionName());
                webAppVH.setRegion(Util.getRegionValue(subscription, webApp.regionName()));
                webAppVH.setResourceGroupName(webApp.resourceGroupName());
                if (webApp.ftpsState() != null) {
                    webAppVH.setFtpsState(webApp.ftpsState());
                }
                if (webApp.minTlsVersion() != null) {
                    webAppVH.setMinTlsVersion(webApp.minTlsVersion().toString());
                }
                // authsettings/list needs Microsoft.Web/sites/config/list/action, which Reader does not
                // grant. Keep the web app and leave authEnabled unknown (null) when it is denied.
                try {
                    webAppVH.setAuthEnabled(webApp.getAuthenticationConfig().inner().enabled());
                } catch (Exception authEx) {
                    log.warn("Unable to read authentication settings for web app {}: {}", webApp.id(), authEx.getMessage());
                    webAppVH.setAuthEnabled(null);
                }
                webAppVH.setId(webApp.id());
                webAppVH.setHttpsOnly(webApp.httpsOnly());
                webAppVH.setClientCertEnabled(webApp.clientCertEnabled());
                webAppVH.setTags(webApp.tags());
                webAppVH.setSystemAssignedManagedServiceIdentityPrincipalId(webApp.systemAssignedManagedServiceIdentityPrincipalId());
                webAppVH.setName(webApp.name());
                webAppList.add(webAppVH);
            } catch (DefaultErrorResponseException e) {
                log.error("Error Collecting Web App info", e);
                ErrorManageUtil.uploadError(webAppVH.getSubscription(), webAppVH.getRegion(), "webapp", e.getMessage());
            } catch (Exception exception) {
                String errorMessage = String.format("Error occurred while collecting WebAppInventory for subscriptionId: %s, subscriptionName: %s", subscription.getSubscriptionId(), subscription.getSubscriptionName());
                log.error(errorMessage, exception);
                Util.eCount.getAndIncrement();
                log.debug("Current error count after exception occurred in WebAppInventory collector: {}", Util.eCount.get());

            }
        }

        return webAppList;
    }

    @Override
    public List<? extends AzureVH> collect(SubscriptionVH subscription, Map<String, Map<String, String>> tagMap) {
        throw new UnsupportedOperationException();
    }
}
