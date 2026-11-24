export class ApiError extends Error {
    readonly status: number;
    name = "ApiError";

    constructor(message: string, status: number) {
        super(message);
        this.status = status;
    }
}