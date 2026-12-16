package com.gnilc.fission.customer.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.auth.authz.rbac.entity.bo.RoleBo;
import com.gnilc.auth.authz.rbac.service.RoleService;
import com.gnilc.auth.authz.rbac.service.UserService;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.AuthenticationFailedException;
import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.exception.UnauthorizedException;
import com.gnilc.common.exception.UnknownErrorException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.common.ip2.Ip2LocationResult;
import com.gnilc.fission.common.ip2.Ip2LocationService;
import com.gnilc.fission.customer.dao.CustomerDao;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.entity.dto.CustomerBalanceAdjustmentDto;
import com.gnilc.fission.customer.entity.dto.CustomerAgentDto;
import com.gnilc.fission.customer.entity.dto.CustomerDailyEarningRateDto;
import com.gnilc.fission.customer.entity.dto.CustomerLoginDto;
import com.gnilc.fission.customer.entity.dto.CustomerLoginPasswordChangeDto;
import com.gnilc.fission.customer.entity.dto.CustomerLoginPasswordReplacementDto;
import com.gnilc.fission.customer.entity.dto.CustomerPageDto;
import com.gnilc.fission.customer.entity.dto.CustomerProfileDto;
import com.gnilc.fission.customer.entity.dto.CustomerRegistrationDto;
import com.gnilc.fission.customer.entity.dto.CustomerRealCustomerDto;
import com.gnilc.fission.customer.entity.dto.CustomerStatusDto;
import com.gnilc.fission.customer.entity.vo.CustomerDetailVo;
import com.gnilc.fission.customer.entity.vo.CustomerInfoVo;
import com.gnilc.fission.customer.entity.vo.CustomerSummaryVo;
import com.gnilc.fission.customer.entity.vo.CustomerTokenVo;
import com.gnilc.fission.customer.entity.vo.VipProgressVo;
import com.gnilc.fission.customer.service.CustomerContextService;
import com.gnilc.fission.customer.service.CustomerService;
import com.gnilc.fission.customer.service.CustomerLoginPasswordService;
import com.gnilc.fission.customer.service.CustomerPresenceService;
import com.gnilc.fission.customer.service.TeamCustomerService;
import com.gnilc.fission.customer.service.VipLevelService;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import com.gnilc.fission.finance.service.CustomerBalanceMovementService;
import com.gnilc.fission.image.service.ImageService;
import com.gnilc.fission.session.CustomerSessionManager;
import com.gnilc.fission.session.SessionTokenPair;
import com.gnilc.fission.setting.SettingKeys;
import com.gnilc.fission.setting.service.SettingService;
import com.gnilc.fission.utils.DecimalRules;
import com.gnilc.fission.utils.FinancialAmountRules;
import jakarta.validation.Validator;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

import static com.gnilc.fission.customer.constant.TeamCustomerConstant.MAX_REFERRAL_LEVEL;
import static com.gnilc.fission.customer.PhoneIdentityRules.SUPPORTED_DIAL_CODES;
import com.gnilc.fission.customer.PhoneIdentityRules;

/**
 * 编排 Customer 身份、邀请注册、资料和会话。
 */
@Service
public class CustomerServiceImpl extends ServiceImpl<CustomerDao, CustomerBo>
        implements CustomerService {
    private static final String CUSTOMER_ROLE = "customer";
    private static final int INVITATION_CODE_ATTEMPTS = 5;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int NICKNAME_MAX_LENGTH = 255;
    private static final int PROFILE_VALUE_MAX_LENGTH = 500;
    private static final int EMAIL_MAX_LENGTH = 255;
    private static final BigDecimal MIN_DAILY_EARNING_RATE = new BigDecimal("0.01");
    private static final BigDecimal MAX_DAILY_EARNING_RATE = new BigDecimal("100.00");
    private static final Pattern DAILY_EARNING_RATE_PATTERN = Pattern.compile(
            "(?:0|[1-9][0-9]{0,2})(?:\\.[0-9]+)?");
    private static final Pattern TEXT_VALUE_PATTERN = Pattern.compile("\\S(?:.*\\S)?");
    private static final Pattern COUNTRY_CODE_PATTERN = Pattern.compile("[A-Za-z]{2}");

    private final CustomerSessionManager sessionManager;
    private final CustomerLoginPasswordService customerLoginPasswordService;
    private final RoleService roleService;
    private final UserService userService;
    private final TeamCustomerService teamCustomerService;
    private final SettingService settingService;
    private final CustomerBalanceMovementService balanceMovements;
    private final CustomerDao customerDao;
    private final CustomerPresenceService customerPresenceService;
    private final ImageService imageService;
    private final Ip2LocationService ip2LocationService;
    private final CustomerContextService customerContextService;
    private final VipLevelService vipLevelService;
    private final Validator validator;
    private final I18nMessageService i18nMessageService;

    /** 创建 Customer 应用服务。 */
    public CustomerServiceImpl(
            CustomerSessionManager sessionManager,
            CustomerLoginPasswordService customerLoginPasswordService,
            RoleService roleService,
            UserService userService,
            TeamCustomerService teamCustomerService,
            SettingService settingService,
            CustomerBalanceMovementService balanceMovements,
            CustomerDao customerDao,
            CustomerPresenceService customerPresenceService,
            ImageService imageService,
            Ip2LocationService ip2LocationService,
            CustomerContextService customerContextService,
            VipLevelService vipLevelService,
            Validator validator,
            I18nMessageService i18nMessageService) {
        this.sessionManager = sessionManager;
        this.customerLoginPasswordService = customerLoginPasswordService;
        this.roleService = roleService;
        this.userService = userService;
        this.teamCustomerService = teamCustomerService;
        this.settingService = settingService;
        this.balanceMovements = balanceMovements;
        this.customerDao = customerDao;
        this.customerPresenceService = customerPresenceService;
        this.imageService = imageService;
        this.ip2LocationService = ip2LocationService;
        this.customerContextService = customerContextService;
        this.vipLevelService = vipLevelService;
        this.validator = validator;
        this.i18nMessageService = i18nMessageService;
    }

    /** 原子完成受邀请 Customer 注册。 */
    @Transactional
    @Override
    public void register(CustomerRegistrationDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.customer.registration.required"));
        String phone = dto.getPhone();
        String ownerInvitationCode = dto.getInvitationCode();
        validateCustomer(dto, phone, ownerInvitationCode);
        Preconditions.checkCondition(getCustomerByPhone(dto.getDialCode(), phone) == null,
                i18nMessageService.get("system.customer.phone.exists"));

        CustomerBo referrer = getCustomerByInvitationCode(ownerInvitationCode);
        Preconditions.checkArgument(referrer != null,
                i18nMessageService.get("system.customer.invitationCode.notFound"));
        Preconditions.checkCondition(Boolean.TRUE.equals(referrer.getStatus()),
                i18nMessageService.get("system.customer.invitationCode.ownerDisabled"));
        List<CustomerBo> ancestors = resolveAncestors(referrer);
        BigDecimal registrationGift = settingService.get(
                SettingKeys.REG_GIFT_AMOUNT);
        Ip2LocationResult registrationNetwork = ip2LocationService.getLocation();

        Long userId = userService.createUser();
        Preconditions.checkError(userId != null,
                i18nMessageService.get("system.customer.registration.failed"));
        CustomerBo customer = createCustomer(
                dto, phone, referrer, registrationNetwork, userId);
        saveCustomer(customer);
        Preconditions.checkError(userService.bindRole(userId, CUSTOMER_ROLE),
                i18nMessageService.get("system.customer.registration.failed"));

        teamCustomerService.createRelationships(
                ancestors.stream().map(CustomerBo::getId).toList(), customer.getId());
        if (registrationGift.signum() > 0) {
            creditRegistrationGift(customer.getId(), registrationGift);
        }
    }

    /** 校验 Customer 凭据并创建 Session。 */
    @Override
    public CustomerTokenVo login(CustomerLoginDto dto) {
        String dialCode = dto == null ? null : dto.getDialCode();
        String phone = dto == null ? null : dto.getPhone();
        String password = dto == null ? null : dto.getPassword();
        CustomerBo customer = dto == null
                || dialCode == null
                || !SUPPORTED_DIAL_CODES.contains(dialCode)
                || !PhoneIdentityRules.isNationalNumber(phone)
                ? null
                : getCustomerByPhone(dialCode, phone);
        if (customer == null || StringUtils.isBlank(password)
                || !customerLoginPasswordService.matches(password, customer.getPassword())) {
            throw new AuthenticationFailedException(
                    i18nMessageService.get("system.customer.login.invalidCredentials"));
        }
        if (!Boolean.TRUE.equals(customer.getStatus())) {
            throw new IllegalConditionException(i18nMessageService.get("system.customer.login.disabled"));
        }
        SessionTokenPair pair = sessionManager.createSession(customer.getUserId());
        return CustomerTokenVo.of(pair.getAccessToken(), pair.getRefreshToken());
    }

    /** 校验 Customer 状态并刷新 Session。 */
    @Override
    public CustomerTokenVo refresh(String refreshToken) {
        if (StringUtils.isBlank(refreshToken)) {
            throw new UnauthorizedException(i18nMessageService.get("system.auth.session.expired"));
        }
        Long userId = sessionManager.resolveRefreshUserId(refreshToken);
        if (userId == null) {
            throw new UnauthorizedException(i18nMessageService.get("system.auth.session.expired"));
        }
        CustomerBo customer = getCustomerByUserId(userId);
        if (customer == null) {
            throw new UnauthorizedException(i18nMessageService.get("system.auth.session.expired"));
        }
        if (!Boolean.TRUE.equals(customer.getStatus())) {
            sessionManager.cleanupUserSessions(userId);
            throw new IllegalConditionException(i18nMessageService.get("system.customer.login.disabled"));
        }
        SessionTokenPair pair = sessionManager.refreshSession(refreshToken);
        if (pair == null) {
            throw new UnauthorizedException(i18nMessageService.get("system.auth.session.expired"));
        }
        return CustomerTokenVo.of(pair.getAccessToken(), pair.getRefreshToken());
    }

    /** 注销 Refresh Token 对应的 Customer Session。 */
    @Override
    public void logout(String refreshToken) {
        if (StringUtils.isBlank(refreshToken) || !sessionManager.logout(refreshToken)) {
            throw new UnauthorizedException(i18nMessageService.get("system.auth.unauthorized"));
        }
    }

    /** 查询当前 Customer 信息并续期 Online Presence。 */
    @Override
    public CustomerInfoVo getUserInfo() {
        CustomerBo customer = customerContextService.findCurrentCustomer();
        if (customer == null) {
            return null;
        }
        customerPresenceService.touch(customer);
        CustomerInfoVo info = new CustomerInfoVo();
        info.setDialCode(customer.getDialCode());
        info.setPhone(customer.getPhone());
        info.setNickname(customer.getNickname());
        info.setAvatar(customer.getAvatar());
        info.setEmail(customer.getEmail());
        info.setPaymentPasswordSet(StringUtils.isNotBlank(customer.getPaymentPassword()));
        info.setBalance(customer.getBalance());
        info.setComputeWalletBalance(customer.getComputeWalletBalance());
        info.setComputeEarningTotal(customer.getComputeEarningTotal());
        info.setDepositTotal(customer.getDepositTotal());
        info.setWithdrawTotal(customer.getWithdrawTotal());
        info.setCurrency("NGN");
        info.setInvitationCode(customer.getInvitationCode());
        return info;
    }

    /** 更新当前 Customer Profile。 */
    @Transactional
    @Override
    public void updateProfile(CustomerProfileDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.customer.profile.required"));
        String nickname = dto.getNickname();
        Preconditions.checkArgument(StringUtils.isNotEmpty(nickname),
                i18nMessageService.get("system.customer.nickname.required"));
        Preconditions.checkArgument(TEXT_VALUE_PATTERN.matcher(nickname).matches(),
                i18nMessageService.get("system.customer.nickname.invalid"));
        Preconditions.checkArgument(
                nickname.codePointCount(0, nickname.length()) <= NICKNAME_MAX_LENGTH,
                i18nMessageService.get("system.customer.nickname.tooLong", NICKNAME_MAX_LENGTH));

        String avatar = dto.getAvatar();
        Preconditions.checkArgument(avatar == null || StringUtils.isNotEmpty(avatar),
                i18nMessageService.get("system.customer.avatar.invalid"));
        Preconditions.checkArgument(avatar == null
                        || avatar.codePointCount(0, avatar.length()) <= PROFILE_VALUE_MAX_LENGTH,
                i18nMessageService.get("system.customer.avatar.tooLong", PROFILE_VALUE_MAX_LENGTH));
        Preconditions.checkCondition(avatar == null || imageService.isReady(avatar),
                i18nMessageService.get("system.customer.avatar.invalid"));

        String email = dto.getEmail();
        Preconditions.checkArgument(email == null
                        || !email.isEmpty()
                        && email.codePointCount(0, email.length()) <= EMAIL_MAX_LENGTH
                        && validator.validateValue(
                                CustomerProfileDto.class, "email", email).isEmpty(),
                i18nMessageService.get("system.customer.email.invalid"));

        CustomerBo customer = customerContextService.requireCurrentCustomer();
        boolean updated = lambdaUpdate()
                .set(CustomerBo::getNickname, nickname)
                .set(CustomerBo::getAvatar, avatar)
                .set(CustomerBo::getEmail, email)
                .eq(CustomerBo::getId, customer.getId())
                .update();
        Preconditions.checkError(updated,
                i18nMessageService.get("system.customer.profile.update.failed"));
    }

    /** 修改当前 Customer 登录密码。 */
    @Transactional
    @Override
    public void changePassword(CustomerLoginPasswordChangeDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.customer.password.change.required"));
        Preconditions.checkArgument(StringUtils.isNotBlank(dto.getCurrentPassword()),
                i18nMessageService.get("system.customer.password.current.required"));
        customerLoginPasswordService.validate(dto.getNewPassword());

        CustomerBo customer = customerContextService.requireCurrentCustomer();
        Preconditions.checkArgument(customerLoginPasswordService.matches(
                        dto.getCurrentPassword(), customer.getPassword()),
                i18nMessageService.get("system.customer.password.current.incorrect"));
        boolean updated = lambdaUpdate()
                .set(CustomerBo::getPassword, customerLoginPasswordService.encode(dto.getNewPassword()))
                .eq(CustomerBo::getId, customer.getId())
                .update();
        Preconditions.checkError(updated,
                i18nMessageService.get("system.customer.password.update.failed"));
    }

    /** 分页查询 Customer 信息。 */
    @Override
    public PageResult<CustomerSummaryVo> getCustomerPage(CustomerPageDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.customer.query.required"));
        Integer vipLevel = dto.getVipLevel();
        Preconditions.checkArgument(vipLevel == null || vipLevel >= 0 && vipLevel <= VipLevelService.MAX_LEVEL,
                i18nMessageService.get("system.vip.level.invalid"));
        String dialCode = dto.getDialCode();
        String phone = dto.getPhone();
        boolean dialCodeSpecified = StringUtils.isNotBlank(dialCode);
        boolean phoneSpecified = StringUtils.isNotBlank(phone);
        Preconditions.checkArgument(
                !dialCodeSpecified || SUPPORTED_DIAL_CODES.contains(dialCode),
                i18nMessageService.get(
                        "system.customer.countryCallingCode.unsupported"));
        Preconditions.checkArgument(!phoneSpecified || PhoneIdentityRules.isNationalNumber(phone),
                i18nMessageService.get("system.customer.phone.invalid"));
        Preconditions.checkArgument(
                (dto.getActiveTimeFrom() == null || dto.getActiveTimeTo() == null
                    || !dto.getActiveTimeFrom().isAfter(dto.getActiveTimeTo()))
                && (dto.getCreateTimeFrom() == null || dto.getCreateTimeTo() == null
                    || !dto.getCreateTimeFrom().isAfter(dto.getCreateTimeTo())),
                i18nMessageService.get("system.customer.time.range.invalid"));
        IPage<CustomerBo> page = lambdaQuery()
                .eq(dialCodeSpecified, CustomerBo::getDialCode, dialCode)
                .eq(phoneSpecified, CustomerBo::getPhone, phone)
                .eq(vipLevel != null, CustomerBo::getVipLevel, vipLevel)
                .eq(dto.getEverDeposited() != null, CustomerBo::getEverDeposited, dto.getEverDeposited())
                .ge(dto.getActiveTimeFrom() != null, CustomerBo::getActiveTime, dto.getActiveTimeFrom())
                .le(dto.getActiveTimeTo() != null, CustomerBo::getActiveTime, dto.getActiveTimeTo())
                .ge(dto.getCreateTimeFrom() != null, CustomerBo::getCreateTime, dto.getCreateTimeFrom())
                .le(dto.getCreateTimeTo() != null, CustomerBo::getCreateTime, dto.getCreateTimeTo())
                .eq(dto.getStatus() != null, CustomerBo::getStatus, dto.getStatus())
                .eq(dto.getRealCustomer() != null,
                        CustomerBo::getRealCustomer, dto.getRealCustomer())
                .orderByDesc(CustomerBo::getCreateTime)
                .orderByDesc(CustomerBo::getId)
                .page(dto.getPage());
        List<Long> customerIds = page.getRecords().stream()
                .map(CustomerBo::getId)
                .toList();
        Map<Long, Long> directRegistrationCounts =
                teamCustomerService.getDirectRegistrationCounts(customerIds);
        Map<Long, CustomerBo> referrers = getCustomersById(page.getRecords().stream()
                .map(CustomerBo::getReferrerId)
                .filter(Objects::nonNull)
                .distinct()
                .toList());
        List<CustomerSummaryVo> customers = new ArrayList<>(page.getRecords().size());
        List<String> normalCountryCodes =
                settingService.getNormalRegistrationCountryCodes();
        boolean countryWarningEnabled =
                normalCountryCodes != null && !normalCountryCodes.isEmpty();
        for (CustomerBo customer : page.getRecords()) {
            CustomerSummaryVo result = new CustomerSummaryVo();
            result.setId(customer.getId());
            result.setCreateTime(customer.getCreateTime());
            result.setDialCode(customer.getDialCode());
            result.setPhone(customer.getPhone());
            result.setNickname(customer.getNickname());
            result.setAvatar(customer.getAvatar());
            result.setEmail(customer.getEmail());
            result.setStatus(customer.getStatus());
            result.setEverDeposited(customer.getEverDeposited());
            result.setRealCustomer(customer.getRealCustomer());
            result.setAgent(customer.getAgent());
            CustomerBo referrer = customer.getReferrerId() == null
                    ? null : referrers.get(customer.getReferrerId());
            if (referrer != null) {
                result.setReferrerDialCode(referrer.getDialCode());
                result.setReferrerPhone(referrer.getPhone());
            }
            result.setPaymentPasswordSet(StringUtils.isNotBlank(customer.getPaymentPassword()));
            result.setVipLevel(customer.getVipLevel());
            result.setVipExperience(customer.getVipExperience());
            result.setBalance(customer.getBalance());
            result.setComputeWalletBalance(customer.getComputeWalletBalance());
            result.setComputeEarningTotal(customer.getComputeEarningTotal());
            result.setDepositTotal(customer.getDepositTotal());
            result.setWithdrawTotal(customer.getWithdrawTotal());
            result.setQualifiedCount(customer.getQualifiedCount());
            result.setDirectRegistrationCount(
                    directRegistrationCounts.getOrDefault(customer.getId(), 0L));
            result.setReferralTier(customer.getReferralTier());
            result.setAutoTier(customer.getAutoTier());
            result.setOnline(customerPresenceService.isOnline(customer.getId()));
            result.setActiveTime(customer.getActiveTime());
            result.setRegIp(customer.getRegIp());
            result.setRegCountryCode(customer.getRegCountryCode());
            result.setCountryAbnormal(
                    countryWarningEnabled
                            && isCountryOutsideNormalCountries(
                                    customer.getRegCountryCode(), normalCountryCodes)
                            && isCountryOutsideNormalCountries(
                                    customer.getActiveCountryCode(), normalCountryCodes));
            result.setRegRegion(customer.getRegRegion());
            result.setRegCity(customer.getRegCity());
            result.setActiveIp(customer.getActiveIp());
            result.setActiveCountryCode(customer.getActiveCountryCode());
            result.setActiveRegion(customer.getActiveRegion());
            result.setActiveCity(customer.getActiveCity());
            result.setCurrency("NGN");
            customers.add(result);
        }
        return PageResult.of(page, customers);
    }

    private boolean isCountryOutsideNormalCountries(
            String countryCode,
            List<String> normalCountryCodes) {
        return countryCode != null
                && COUNTRY_CODE_PATTERN.matcher(countryCode).matches()
                && !normalCountryCodes.contains(countryCode.toUpperCase(Locale.ROOT));
    }

    /** 查询指定 Customer 信息。 */
    @Override
    @Transactional(readOnly = true)
    public CustomerDetailVo getCustomerInfo(Long customerId) {
        CustomerBo customer = customerContextService.requireCustomer(customerId);
        CustomerDetailVo result = new CustomerDetailVo();
        VipProgressVo vip = vipLevelService.progressFor(customer);
        result.setVipLevel(vip.getVipLevel());
        result.setVipExperience(vip.getVipExperience());
        result.setNextVipLevel(vip.getNextVipLevel());
        result.setRemainingExperience(vip.getRemainingExperience());
        result.setId(customer.getId());
        result.setCreateTime(customer.getCreateTime());
        result.setDialCode(customer.getDialCode());
        result.setPhone(customer.getPhone());
        result.setNickname(customer.getNickname());
        result.setAvatar(customer.getAvatar());
        result.setEmail(customer.getEmail());
        result.setStatus(customer.getStatus());
        result.setEverDeposited(customer.getEverDeposited());
        result.setRealCustomer(customer.getRealCustomer());
        result.setAgent(customer.getAgent());
        result.setPaymentPasswordSet(StringUtils.isNotBlank(customer.getPaymentPassword()));
        result.setBalance(customer.getBalance());
        result.setComputeWalletBalance(customer.getComputeWalletBalance());
        result.setComputeEarningTotal(customer.getComputeEarningTotal());
        result.setDailyEarningRateOverride(customer.getDailyEarningRateOverride());
        result.setDepositTotal(customer.getDepositTotal());
        result.setWithdrawTotal(customer.getWithdrawTotal());
        result.setCurrency("NGN");
        result.setQualifiedCount(customer.getQualifiedCount());
        long level1TeamCount = teamCustomerService.getTeamCustomerCount(customer.getId(), 1);
        result.setDirectRegistrationCount(level1TeamCount);
        result.setLevel1TeamCount(level1TeamCount);
        result.setLevel2TeamCount(
                teamCustomerService.getTeamCustomerCount(customer.getId(), 2));
        result.setLevel3TeamCount(
                teamCustomerService.getTeamCustomerCount(customer.getId(), 3));
        result.setReferralTier(customer.getReferralTier());
        result.setAutoTier(customer.getAutoTier());
        result.setInvitationCode(customer.getInvitationCode());
        result.setReferrerId(customer.getReferrerId());
        result.setRegIp(customer.getRegIp());
        result.setRegCountryCode(customer.getRegCountryCode());
        result.setRegRegion(customer.getRegRegion());
        result.setRegCity(customer.getRegCity());
        result.setActiveIp(customer.getActiveIp());
        result.setActiveCountryCode(customer.getActiveCountryCode());
        result.setActiveRegion(customer.getActiveRegion());
        result.setActiveCity(customer.getActiveCity());
        result.setOnline(customerPresenceService.isOnline(customer.getId()));
        return result;
    }

    /** 替换指定 Customer 登录密码。 */
    @Transactional
    @Override
    public void replacePassword(CustomerLoginPasswordReplacementDto dto) {
        Long customerId = dto == null ? null : dto.getCustomerId();
        String newPassword = dto == null ? null : dto.getNewPassword();
        CustomerBo customer = customerContextService.requireCustomer(customerId);
        customerLoginPasswordService.validate(newPassword);
        boolean updated = lambdaUpdate()
                .set(CustomerBo::getPassword, customerLoginPasswordService.encode(newPassword))
                .eq(CustomerBo::getId, customer.getId())
                .update();
        Preconditions.checkError(updated,
                i18nMessageService.get("system.customer.password.update.failed"));
    }

    /** 更新指定 Customer Account Status。 */
    @Transactional
    @Override
    public void updateStatus(CustomerStatusDto dto) {
        Long customerId = dto == null ? null : dto.getCustomerId();
        Boolean status = dto == null ? null : dto.getStatus();
        Preconditions.checkArgument(status != null,
                i18nMessageService.get("system.customer.status.required"));
        CustomerBo customer = customerContextService.requireCustomer(customerId);
        if (Objects.equals(customer.getStatus(), status)) {
            return;
        }
        boolean updated = lambdaUpdate()
                .set(CustomerBo::getStatus, status)
                .eq(CustomerBo::getId, customer.getId())
                .update();
        Preconditions.checkError(updated,
                i18nMessageService.get("system.customer.status.update.failed"));
        if (Boolean.FALSE.equals(status)) {
            sessionManager.cleanupUserSessionsAfterCommit(customer.getUserId());
        }
    }

    /** 更新指定 Customer 是否参与运营统计。 */
    @Transactional
    @Override
    public void updateRealCustomer(CustomerRealCustomerDto dto) {
        Long customerId = dto == null ? null : dto.getCustomerId();
        Boolean realCustomer = dto == null ? null : dto.getRealCustomer();
        Preconditions.checkArgument(realCustomer != null,
                i18nMessageService.get("system.customer.realCustomer.required"));
        CustomerBo customer = customerContextService.requireCustomer(customerId);
        if (Objects.equals(customer.getRealCustomer(), realCustomer)) {
            return;
        }
        Preconditions.checkError(lambdaUpdate()
                        .set(CustomerBo::getRealCustomer, realCustomer)
                        .eq(CustomerBo::getId, customer.getId())
                        .update(),
                i18nMessageService.get("system.customer.realCustomer.update.failed"));
    }

    /** 更新指定 Customer Agent Classification。 */
    @Transactional
    @Override
    public void updateAgent(CustomerAgentDto dto) {
        Long customerId = dto == null ? null : dto.getCustomerId();
        Boolean agent = dto == null ? null : dto.getAgent();
        Preconditions.checkArgument(agent != null,
                i18nMessageService.get("system.customer.agent.required"));
        CustomerBo customer = customerContextService.requireCustomer(customerId);
        if (Objects.equals(customer.getAgent(), agent)) {
            return;
        }
        Preconditions.checkError(lambdaUpdate()
                        .set(CustomerBo::getAgent, agent)
                        .eq(CustomerBo::getId, customer.getId())
                        .update(),
                i18nMessageService.get("system.customer.agent.update.failed"));
    }

    private Map<Long, CustomerBo> getCustomersById(List<Long> customerIds) {
        if (customerIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, CustomerBo> customers = new HashMap<>();
        for (CustomerBo customer : lambdaQuery()
                .eq(CustomerBo::getDel, 0)
                .in(CustomerBo::getId, customerIds)
                .list()) {
            customers.put(customer.getId(), customer);
        }
        return customers;
    }

    /** 设置或清空指定 Customer 的 Daily Earning Rate Override。 */
    @Transactional
    @Override
    public void updateDailyEarningRateOverride(CustomerDailyEarningRateDto dto) {
        Long customerId = dto == null ? null : dto.getCustomerId();
        CustomerBo customer = customerContextService.requireCustomer(customerId);
        BigDecimal rate = parseDailyEarningRateOverride(
                dto.getDailyEarningRateOverride());
        if (sameDecimal(customer.getDailyEarningRateOverride(), rate)) {
            return;
        }
        Preconditions.checkError(lambdaUpdate()
                        .set(CustomerBo::getDailyEarningRateOverride, rate)
                        .eq(CustomerBo::getId, customer.getId())
                        .update(),
                i18nMessageService.get("system.customer.dailyEarningRate.update.failed"));
    }

    /** 以 Company Reward 增加指定 Customer 的可用余额。 */
    @Transactional
    @Override
    public void addBalance(CustomerBalanceAdjustmentDto dto) {
        adjustBalance(dto, LedgerType.COMPANY_REWARD);
    }

    /** 以 Penalty 扣减指定 Customer 的可用余额。 */
    @Transactional
    @Override
    public void deductBalance(CustomerBalanceAdjustmentDto dto) {
        adjustBalance(dto, LedgerType.PENALTY);
    }

    /** 原子增加 Customer Deposit Total，不改变 Customer Balance。 */
    @Transactional(propagation = Propagation.MANDATORY)
    @Override
    public boolean increaseDepositTotal(Long customerId, BigDecimal paidAmount) {
        validateCustomerId(customerId);
        return customerDao.increaseDepositTotal(
                customerId, formatAmount(paidAmount)) == 1;
    }

    @Override
    public boolean markEverDeposited(Long customerId) {
        validateCustomerId(customerId);
        return customerDao.markEverDeposited(customerId) == 1;
    }

    @Transactional
    @Override
    public void markEverPurchasedProduct(Long customerId) {
        validateCustomerId(customerId);
        lambdaUpdate()
                .set(CustomerBo::getEverPurchasedProduct, true)
                .eq(CustomerBo::getId, customerId)
                .eq(CustomerBo::getEverPurchasedProduct, false)
                .update();
    }

    @Override
    public boolean incrementQualifiedCount(Long customerId) {
        validateCustomerId(customerId);
        return customerDao.incrementQualifiedCount(customerId) == 1;
    }

    @Override
    public boolean updateAutomaticTier(
            Long customerId,
            String currentTier,
            String nextTier) {
        validateCustomerId(customerId);
        return customerDao.updateAutomaticTier(customerId, currentTier, nextTier) == 1;
    }

    @Override
    public List<CustomerBo> getReferralAncestors(Long teamCustomerId) {
        validateCustomerId(teamCustomerId);
        return customerDao.selectReferralAncestors(teamCustomerId);
    }

    @Override
    public boolean increaseWithdrawTotal(Long customerId, BigDecimal amount) {
        validateCustomerId(customerId);
        return customerDao.increaseWithdrawTotal(customerId, formatAmount(amount)) == 1;
    }

    /**
     * 按 Phone Identity 原值查询有效 Customer。
     */
    @Override
    public CustomerBo getCustomerByPhone(String dialCode, String phone) {
        if (StringUtils.isBlank(dialCode) || StringUtils.isBlank(phone)) {
            return null;
        }
        return lambdaQuery()
                .eq(CustomerBo::getDialCode, dialCode)
                .eq(CustomerBo::getPhone, phone)
                .one();
    }

    /**
     * 按邀请码查询有效 Customer。
     */
    @Override
    public CustomerBo getCustomerByInvitationCode(String invitationCode) {
        if (StringUtils.isBlank(invitationCode)) {
            return null;
        }
        return lambdaQuery().eq(CustomerBo::getInvitationCode, invitationCode).one();
    }

    /**
     * 按 RBAC User ID 查询有效 Customer。
     */
    @Override
    public CustomerBo getCustomerByUserId(Long userId) {
        if (userId == null) {
            return null;
        }
        return lambdaQuery().eq(CustomerBo::getUserId, userId).one();
    }

    /**
     * 按 Customer ID 查询有效 Customer。
     */
    @Override
    public CustomerBo getCustomer(Long customerId) {
        return getCustomer(customerId, false);
    }

    /**
     * 按 Customer ID 查询有效 Customer，并按需锁定记录。
     */
    @Override
    public CustomerBo getCustomer(Long customerId, boolean lock) {
        if (customerId == null) {
            return null;
        }
        return lambdaQuery()
                .eq(CustomerBo::getId, customerId)
                .last(lock, " FOR UPDATE")
                .one();
    }

    /** 校验 Customer 注册输入。 */
    private void validateCustomer(CustomerRegistrationDto dto, String phone, String invitationCode) {
        Preconditions.checkArgument(dto.getDialCode() != null
                        && SUPPORTED_DIAL_CODES.contains(dto.getDialCode()),
                i18nMessageService.get(
                        "system.customer.countryCallingCode.unsupported"));
        Preconditions.checkArgument(PhoneIdentityRules.isNationalNumber(phone),
                i18nMessageService.get("system.customer.phone.invalid"));
        customerLoginPasswordService.validate(dto.getPassword());
        Preconditions.checkArgument(invitationCode != null,
                i18nMessageService.get("system.customer.invitationCode.required"));
        Preconditions.checkArgument(invitationCode.matches("[0-9]{6}")
                        && !"000000".equals(invitationCode),
                i18nMessageService.get("system.customer.invitationCode.invalid"));
    }

    /** 记录注册赠送余额和对应 Customer Balance Ledger Entry。 */
    private void creditRegistrationGift(Long customerId, BigDecimal amount) {
        BigDecimal formattedAmount = formatAmount(amount);
        balanceMovements.apply(
                customerId,
                LedgerType.REGISTRATION_GIFT,
                formattedAmount,
                customerId.toString());
    }

    /** 校验 Admin 调账输入，并请求一个 Customer Balance Movement。 */
    private void adjustBalance(CustomerBalanceAdjustmentDto dto, LedgerType type) {
        Long customerId = dto == null ? null : dto.getCustomerId();
        validateCustomerId(customerId);
        BigDecimal amount = formatPositiveAdjustmentAmount(dto.getAmount());
        balanceMovements.apply(
                customerId,
                type,
                amount,
                UUID.randomUUID().toString().replace("-", ""));
    }

    /** 校验 Customer ID。 */
    private void validateCustomerId(Long customerId) {
        Preconditions.checkArgument(customerId != null && customerId > 0,
                i18nMessageService.get("system.customer.selection.required"));
    }

    /** 校验统一存储精度并格式化非负金额。 */
    private BigDecimal formatAmount(BigDecimal amount) {
        Preconditions.checkArgument(amount != null
                        && amount.signum() >= 0
                        && FinancialAmountRules.hasAtMostStorageScale(amount),
                i18nMessageService.get("system.customer.balance.amount.invalid"));
        return FinancialAmountRules.normalizeStorage(amount);
    }

    /** 校验并格式化 Admin 余额调整的正数金额。 */
    private BigDecimal formatPositiveAdjustmentAmount(BigDecimal amount) {
        Preconditions.checkArgument(amount != null
                        && amount.signum() > 0
                        && DecimalRules.hasAtMostTwoDecimalPlaces(amount)
                        && amount.precision() - amount.scale() <= 17,
                i18nMessageService.get("system.customer.balance.adjustment.amount.invalid"));
        return FinancialAmountRules.normalizeStorage(amount);
    }

    /** 解析可为空的 Customer Daily Earning Rate Override。 */
    private BigDecimal parseDailyEarningRateOverride(String value) {
        if (value == null) {
            return null;
        }
        Preconditions.checkArgument(DAILY_EARNING_RATE_PATTERN.matcher(value).matches(),
                i18nMessageService.get("system.customer.dailyEarningRate.invalid"));
        BigDecimal rate = new BigDecimal(value);
        Preconditions.checkArgument(DecimalRules.hasAtMostTwoDecimalPlaces(rate)
                        && rate.compareTo(MIN_DAILY_EARNING_RATE) >= 0
                        && rate.compareTo(MAX_DAILY_EARNING_RATE) <= 0,
                i18nMessageService.get("system.customer.dailyEarningRate.invalid"));
        return rate.setScale(2, RoundingMode.UNNECESSARY);
    }

    private boolean sameDecimal(BigDecimal left, BigDecimal right) {
        return left == null ? right == null : right != null && left.compareTo(right) == 0;
    }

    /**
     * 完整检查邀请链，仅返回需要持久化的前三层团队所属者。
     */
    private List<CustomerBo> resolveAncestors(CustomerBo referrer) {
        List<CustomerBo> ancestors = new ArrayList<>(MAX_REFERRAL_LEVEL);
        Set<Long> visitedCustomerIds = new HashSet<>();
        CustomerBo ancestor = referrer;
        while (ancestor != null) {
            Long ancestorId = ancestor.getId();
            Preconditions.checkError(ancestorId != null,
                    i18nMessageService.get("system.customer.registration.failed"));
            Preconditions.checkCondition(visitedCustomerIds.add(ancestorId),
                    i18nMessageService.get("system.customer.referral.cycle"));
            if (ancestors.size() < MAX_REFERRAL_LEVEL) {
                ancestors.add(ancestor);
            }
            Long nextAncestorId = ancestor.getReferrerId();
            if (nextAncestorId == null) {
                break;
            }
            ancestor = getCustomer(nextAncestorId);
            Preconditions.checkError(ancestor != null,
                    i18nMessageService.get("system.customer.registration.failed"));
        }
        return ancestors;
    }

    /** 根据注册输入创建尚未持久化的 Customer。 */
    private CustomerBo createCustomer(
            CustomerRegistrationDto dto,
            String phone,
            CustomerBo referrer,
            Ip2LocationResult registrationNetwork,
            Long userId) {
        CustomerBo customer = new CustomerBo();
        customer.setUserId(userId);
        customer.setDialCode(dto.getDialCode());
        customer.setPhone(phone);
        customer.setPassword(customerLoginPasswordService.encode(dto.getPassword()));
        customer.setNickname(phone);
        customer.setStatus(Boolean.TRUE);
        customer.setRealCustomer(Boolean.TRUE);
        customer.setReferrerId(referrer.getId());
        customer.setRegIp(registrationNetwork.getIp());
        customer.setRegCountryCode(registrationNetwork.getCountryCode());
        customer.setRegRegion(registrationNetwork.getRegion());
        customer.setRegCity(registrationNetwork.getCity());
        return customer;
    }

    /** 保存 Customer，并在保存失败时更新邀请码，最多重试五次。 */
    private void saveCustomer(CustomerBo customer) {
        DuplicateKeyException lastFailure = null;
        for (int attempt = 0; attempt < INVITATION_CODE_ATTEMPTS; attempt++) {
            customer.setId(null);
            customer.setInvitationCode(String.format(
                    Locale.ROOT, "%06d", SECURE_RANDOM.nextInt(1, 1_000_000)));
            try {
                if (save(customer)) {
                    return;
                }
            } catch (DuplicateKeyException exception) {
                lastFailure = exception;
            }
        }
        throw new UnknownErrorException(
                i18nMessageService.get("system.customer.registration.failed"), lastFailure);
    }

    /** 查询指定 RBAC User 的去重角色编码。 */
    private List<String> getRoleCodes(Long userId) {
        return Optional.ofNullable(roleService.getRoles(userId)).orElse(List.of()).stream()
                .map(RoleBo::getCode)
                .filter(StringUtils::isNotBlank)
                .distinct()
                .toList();
    }

}
