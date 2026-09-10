import type {ApiErrorResponse} from "../types/apiErrorResponse";

export async function getApiError(response: Response): Promise<ApiErrorResponse | null> {
    try {
        const errorResponse: ApiErrorResponse = await response.json();

        return errorResponse;
    } catch {
        return null;
    }
}