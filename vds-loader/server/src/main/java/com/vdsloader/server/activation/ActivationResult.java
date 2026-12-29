package com.vdsloader.server.activation;

/** Результат попытки активировать/деактивировать VDSLoader кодом из команды {@code /loader}. */
public enum ActivationResult {
	/** Код верный, лоадер активирован. */
	ACTIVATED,
	/** Лоадер уже был активирован. */
	ALREADY_ACTIVATED,
	/** Код верный, лоадер деактивирован. */
	DEACTIVATED,
	/** Лоадер не был активирован, деактивировать нечего. */
	NOT_ACTIVATED,
	/** Код неверный. */
	WRONG_CODE,
	/** Исчерпаны попытки ввода кода: нужен {@code /loader reload} (или перезапуск сервера). */
	LOCKED
}
