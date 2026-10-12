package com.gnilc.fission.compute.entity.dto;
import lombok.Data;
import com.gnilc.fission.compute.entity.ComputeWalletEarningTier;
import java.util.List;
@Data
public class ComputeWalletSettingDto {
    private List<ComputeWalletEarningTier> earningTiers;
}
