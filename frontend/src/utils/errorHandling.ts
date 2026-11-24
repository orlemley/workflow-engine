import type {ApiErrorResponse} from "../types/apiErrorResponse";

export async function getApiErrorResponse(response: Response): Promise<ApiErrorResponse | null> {
    try {
        const errorResponse: ApiErrorResponse = await response.json();

        return errorResponse;
    } catch {
        return null;
    }
}