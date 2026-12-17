# Customer Platform

## Identity

- A **Customer** is a person who uses the Customer Platform. A **Customer Session** represents an authenticated visit under that identity.
- A **Customer Phone Identity** pairs a national phone number with its **Country Calling Code**. The calling code identifies a telephone numbering region independently of language.
- A **Customer Payment Password** authorizes financial operations. The login password authenticates the Customer.
- **Customer Account Status** describes access to the account. **Real Customer Classification** identifies whose activity counts in operational statistics. **Customer Agent Classification** identifies agents for referral attribution.
- **Customer Online Presence** describes recent activity across a customer's sessions. **Customer Active Time** marks the latest transition to online. A **Customer Activity Hour** identifies an hour with recorded activity.

## Editorial content

- An **External Content Image** is an image embedded by external URL, distinct from a Managed Image.
- A **Content Variant** is the version of an editorial resource written for one **Editorial Content Locale**. The interface language and the language of the available content can differ.
- **Announcement Scope** describes the intended audience. An **All-Customer Announcement** addresses everyone. A **Targeted Announcement** addresses a specified set of recipients.
- An **Applicable Announcement** is an enabled announcement that applies to a particular visitor.
- **Announcement Publication Time** marks the most recent enablement, independently of creation or editing.
- **Announcement Acknowledgement** means the visitor confirmed or dismissed a message during the current visit. It is distinct from a permanent read receipt.

## Finance

### Balances and deposits

- **Platform Currency** is the common unit for customer funds and financial records. It is independent of the customer's phone region.
- **Customer Balance** is the money currently available in the customer's main account.
- A **Customer Balance Movement** is a change to that balance. The **Customer Balance Ledger** records these movements. A **Ledger Reference** identifies the business record behind an entry.
- A **Deposit** (充值) is a customer's request to add funds. **Collection** is the payment provider's operation to receive the funds.
- **Deposit Principal** is the amount the customer selected. **Collection Amount** is the amount requested through the provider. **Collected Amount** is the amount received in one payment.
- **Paid Amount** is the total received for a deposit across successful payments. **Deposit Credit** is the amount credited to the customer, including any platform-funded **Deposit Gift**.
- **Customer Deposit Total** measures payments received across deposits, excluding gifts. An **Ever-Deposited Customer** has at least one paid deposit.
- **Collection Initiation** requests a new payment from the provider. **Deposit Continuation** reopens an existing payment.

### Payment channels and banks

- A **Payment Provider** supplies payment services. A **Payment Channel** is one merchant integration with that provider.
- A **Merchant ID** identifies the merchant to the provider. **Provider App ID** identifies a provider application. `Mch` abbreviates merchant.
- **Collection Channel Code** and **Transfer Channel Code** are provider routing codes for incoming and outgoing payments. **Provider Channel Code** is the code associated with a particular transaction.
- A **Payment Channel Snapshot** preserves the channel details used for a particular transaction, independently of the channel's current configuration.
- A **Payment Bank** is the bank identity shared across providers. The **Payment Bank Symbol** is a name-derived identifier used to match that bank across lists.
- A **Provider Bank Code** identifies a bank within a single provider's routing system. It identifies a different resource from a Provider Channel Code.
- **Bank List Synchronization** refreshes a provider's bank mappings from its own list.

### Payment transactions

- A **Payment Transaction** represents the provider-facing operation for a deposit or one withdrawal transfer attempt.
- **Payment Transaction Type** identifies the owning business record's kind. **Payment Transaction Reference** identifies that record. **Payment Operation** describes the provider's action, either Collection or Transfer.
- A **Payment Sub-Transaction** is an individual verified payment result within a Payment Transaction.
- A **Payment Transaction Number** is Fission's merchant reference. A **Provider Transaction Number** is the provider's reference for the same transaction. A **Payment Number** identifies an individual payment.
- **Collection Payment Type** distinguishes the initial payment from later payments for the same transaction.
- **Checkout URL** is where the customer pays. **Collection Redirect URL** is where the browser returns after checkout.
- A **Collection Callback** or **Transfer Callback** is a provider notification sent to the server. A **Callback Acknowledgement** is the server's reply.

### Withdrawals and transfers

- A **Withdrawal** (提现) is a customer's request to take money out. A **Transfer** is the provider's payment to the recipient. A **Transfer Attempt** is one execution of that payment for a withdrawal.
- **Withdrawal Eligibility** is the qualification associated with a prior successful Purchase, independent of whether the order is still active.
- A **Withdrawal Account** is the customer's saved payout destination. A **Withdrawal Transfer Recipient** is the destination associated with a particular withdrawal.
- **Withdrawal Contact Phone** is the recipient's contact number, independent of the Customer Phone Identity.
- **Bank Account Identity** pairs a bank with an account number. Identical account numbers at different banks identify different accounts.
- A **Withdrawal Hold** is the requested amount set aside for a withdrawal. A **Withdrawal Release** restores the held funds to Customer Balance.
- **Transfer Amount** is the net payout after the **Withdrawal Fee**. **Customer Withdrawal Total** measures the requested amounts of paid withdrawals.
- **Transfer Initiation** submits a transfer to the provider. The **Transfer Initiation Result** confirms acceptance of the request. The **Transfer Outcome** describes whether the payment succeeded.
- A **Withdrawal Rejection Reason** explains a refusal during review. A **Withdrawal Termination Reason** explains why further transfer attempts ended.
- The **Withdrawal Submission Window** describes when customers may submit requests. The **Withdrawal Submission Time Zone** defines local dates and times for submission, independently of the Work Schedule.

### Compute Wallet

- The **Compute Wallet** (算力钱包) holds customer funds that earn daily returns. **Compute Wallet Balance** is the amount currently held. **Compute Earning Total** is the lifetime amount earned.
- A **Compute Wallet Earning Tier** pairs a minimum balance with a daily percentage. The **Compute Wallet Earning Rate** is the percentage applicable to the entire eligible balance.
- A **Compute Wallet Settlement Date** is the date an earning belongs to, which may differ from its credit date.
- **Compute Wallet Settlement Balance** is the balance attributable to the start of a settlement date. It can differ from the current wallet balance.

## VIP membership

- **VIP Level** is the membership rank a customer has earned through purchases. **Referral Tier** describes a separate reward bracket.
- **VIP Experience** is the cumulative value of a customer's Earning Product purchases, including expired orders.
- A **VIP Level Rule** associates a rank with a **Cumulative Experience Threshold** and a **VIP Bonus Rate**. Each threshold denotes the total experience required for that rank.

## Market

- An **Earning Product** (收益产品) is an offering that generates earnings through work over a fixed period. A **Product Category** groups related offerings.
- **Purchase Limit** is the maximum number of concurrent orders a customer can have for one product. Expired orders no longer count.
- A **Purchase** is a customer's acquisition of an Earning Product. A **Customer Earning Product Order** represents one purchase and its earning period.
- A **Used Product** is a product with a purchase history, even when all its orders have expired.
- **Daily Base Earning Rate** is the daily rate on an order's principal before the VIP bonus. A **Customer Daily Earning Rate Override** replaces the product's base rate.
- **VIP Bonus Rate** is the percentage of order principal earned in addition to base earnings at a given VIP level. The **VIP Bonus Amount** is the portion of a work earning attributable to that rate.
- **Earning Balance** is an order's earnings awaiting transfer, excluding principal. A **Product Earnings Transfer** moves those earnings into Customer Balance.
- A **Customer Earning Product Ledger Entry** records a movement on a product order, distinct from a movement on the customer's main account.
- **Complete Work** is the customer's action to earn the day's return across eligible orders of one product. The **Work Schedule** identifies eligible weekdays. A **Work Date** is the calendar date of work in the **Work Schedule Time Zone**.

## Referrals

- An **Invitation Code** identifies an inviter during registration. The **Referrer** is the customer who directly invited another customer.
- A **Referral Relationship** links an ancestor and a referred customer at one of three levels. A **Team Customer** is one member of an ancestor's **Customer Team** across those levels.
- A **Customer Descendant** is a customer anywhere below the selected customer in the invitation tree. **Customer Descendant Depth** counts direct invitation links, with no three-level limit.
- A **Qualified Direct Referral** is a direct invitee whose first successful deposit counts toward the referrer's qualification total.
- **Referral Tier** is a customer's reward bracket. A referral level describes distance in the invitation tree.
- A **Referral Level Reward** depends on the relationship level relative to the depositor. A **Referral Tier Reward** depends on the direct referrer's own tier.

## Lottery

- A **Lottery Round** is one invitation-based prize event. Its **Lottery Round Code** identifies the event.
- **Lottery Activity Status** describes whether the operator has enabled a round. **Lottery Progress Status** describes its stage, including whether settlement is complete.
- A **Lottery Entry** is one participation in a round. A **Lottery Number** identifies an entry or a virtual winner within that round.
- A **Lottery Prize Tier** groups prizes of the same value. A **Lottery Prize Slot** is one award place for a winning number. One person can occupy several slots.
- A **Virtual Lottery Winner** is an operator-defined winner without a participating customer account. **Virtual Lottery Entry Count** is a separate addition to the displayed participation count.
- The **Lottery Draw** finalizes the winners selected by the operator. A **Lottery Reward** is the amount awarded for one winning customer number.

## Cash Bonus

- The **Cash Bonus** is a one-time reward credited to Customer Balance after the customer claims it.
- **Cash Bonus Participation** records the customer's decision to join. Earlier purchases and invitations count.
- **Cash Bonus Progress** measures the current stage of eligibility. A customer who can claim has not necessarily been paid.
- A **Qualifying Friend** is an enabled direct invitee who has reached the VIP Level required for the step. This is independent of first-deposit qualification for a Referral Tier.
