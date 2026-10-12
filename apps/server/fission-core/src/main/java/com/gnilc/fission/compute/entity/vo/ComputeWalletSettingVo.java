package com.gnilc.fission.compute.entity.vo;
import lombok.Data;
import com.gnilc.fission.compute.entity.ComputeWalletEarningTier;
import java.util.List;
@Data
public class ComputeWalletSettingVo {
    private List<ComputeWalletEarningTier> earningTiers;
}
