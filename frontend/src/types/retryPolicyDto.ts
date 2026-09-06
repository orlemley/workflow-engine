export type RetryPolicyDto = {
    strategy: string;
    maxAttempts: number;
    initialDelayMs: number;
};