package com.gnilc.fission.compute.service;
import com.gnilc.fission.compute.dao.ComputeWalletDao;
import com.gnilc.fission.setting.SettingKeys;
import com.gnilc.fission.setting.service.SettingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.time.Clock;
@Component
public class ComputeWalletScheduler {
    private static final Logger log = LoggerFactory.getLogger(ComputeWalletScheduler.class);
    private final ComputeWalletDao walletDao;
    private final ComputeWalletService wallets;
    private final SettingService settings;
    private final Clock clock;
    public ComputeWalletScheduler(ComputeWalletDao walletDao, ComputeWalletService wallets,
            SettingService settings, Clock clock) {
        this.walletDao = walletDao; this.wallets = wallets; this.settings = settings; this.clock = clock;
    }
    @Scheduled(fixedDelayString = "PT5M", initialDelayString = "PT1M")
    public void settle() {
        var zone = settings.get(SettingKeys.WORK_SCHEDULE_TIME_ZONE);
        var today = clock.instant().atZone(zone).toLocalDate();
        long afterId = 0;
        while (true) {
            var due = walletDao.dueCustomers(afterId, today, today.atStartOfDay(zone).toInstant());
            if (due.isEmpty()) return;
            for (Long id : due) {
                try { wallets.settle(id); }
                catch (RuntimeException exception) { log.error("Compute Wallet settlement failed for Customer {}", id, exception); }
                afterId = id;
            }
        }
    }
}
