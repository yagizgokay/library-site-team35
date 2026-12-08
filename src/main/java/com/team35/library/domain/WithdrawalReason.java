package com.team35.library.domain;

/** Why a copy was withdrawn (BR-17, S1-Q23): inventory audits need the reason. */
public enum WithdrawalReason {
    LOST,
    DAMAGED,
    OUTDATED,
    OTHER
}
