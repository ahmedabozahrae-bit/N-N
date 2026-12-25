'use strict';

/**
 * Payment provider abstraction layer.
 *
 * IMPORTANT: There is NO official public Vodafone Cash API for personal wallets.
 * Confirmation is strictly manual by the administrator after verifying funds
 * arrived in the wallet. When you later integrate an official gateway
 * (e.g. Paymob / Fawry / Vodafone Merchant), implement the same interface
 * and switch the active provider in settings without changing orders or UI.
 */
class ManualVodafoneCashProvider {
  constructor() {
    this.code = 'MANUAL_VODAFONE_CASH';
    this.requiresManualReview = true;
  }

  buildPaymentInstructions({ orderCode, amountEgp, walletNumber, expiresAt }) {
    return {
      provider: this.code,
      manualReview: true,
      walletNumber,
      amountEgp,
      orderCode,
      expiresAt,
      stepsAr: [
        `افتح تطبيق أنا فودافون أو اطلب *9*7*${walletNumber}*${amountEgp}#`,
        `حوّل مبلغ ${amountEgp} جنيه مصري بالضبط إلى الرقم ${walletNumber}`,
        'احتفظ برقم العملية (Transaction ID) وصورة واضحة لرسالة أو شاشة الإيصال',
        'أدخل الرقم المحوّل منه ورقم العملية وارفع صورة الإيصال بالأسفل',
        'لا نطلب منك أبداً الرقم السري للمحفظة أو أي كود تأكيد (OTP)'
      ]
    };
  }
}

/**
 * Placeholder factory showing clean swap point for future official gateways.
 */
function getPaymentProvider(code) {
  if (code === 'MANUAL_VODAFONE_CASH' || !code) {
    return new ManualVodafoneCashProvider();
  }
  return new ManualVodafoneCashProvider();
}

module.exports = { ManualVodafoneCashProvider, getPaymentProvider };
