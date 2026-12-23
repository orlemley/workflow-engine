//import {ApiError} from "./errors.ts";

export type CsrfToken = {
    headerName: string;
    token: string;
}

let logout: (() => void) | null = null;
let csrfToken: CsrfToken | null = null;

// It is meant for now to be something that just changes the authentication state to unauthenticated
export function setLogout(authenticationSetter: (() => void) | null) {
    logout = authenticationSetter;
}

export function setCsrfToken(springToken: CsrfToken | null) {
    csrfToken = springToken;
}

export async function apiFetch(input: RequestInfo | URL, init?: RequestInit): Promise<Response> {
    if (csrfToken) {
        const headers = new Headers(init?.headers);
        headers.set(csrfToken.headerName, csrfToken.token);
        init = {...init, headers: headers};
    }

    const response = await fetch(input, init)

    if (!(response.ok)) {
        const status = response.status;

        if (status === 401 && !(init?.signal?.aborted)) {
            logout?.();
        }

        // Experimenting with this
        //throw new ApiError(`API request failed with status ${status}`, status);
    }

    return response;
}