export type ApiErrorResponse = {
    code: string;
    message: string;
    fieldErrors: Record<string, string>;
};