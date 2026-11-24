//import {ApiError} from "./errors.ts";

let logout: () => void;

export function setLogout(authenticationSetter: () => void) {
    logout = authenticationSetter;
}

export async function apiFetch(input: RequestInfo | URL, init?: RequestInit): Promise<Response> {
    const response = await fetch(input, init)

    if (!(response.ok)) {
        const status = response.status;

        if (status === 401) {
            logout();
        }

        // Experimenting with this
        //throw new ApiError(`API request failed with status ${status}`, status);
    }

    return response;
}