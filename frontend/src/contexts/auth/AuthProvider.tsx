import {createContext, useState, useEffect, useContext} from "react";
import type {ReactNode} from "react";
import {setCsrfToken, setLogout} from "../../lib/api/wrapper.ts";
import type {AuthenticationStatus} from "./authenticationStatus.ts";

type AuthProviderProps = {
    children: ReactNode;
}

type AuthContextValue = {
    authenticated: AuthenticationStatus;
    setAuthenticated: (value: AuthenticationStatus) => void;
    retryAuthentication: () => void;
}

export const AuthContext = createContext<AuthContextValue | undefined>(undefined);

export function useAuth() {
    const authContext = useContext(AuthContext);

    if (!(authContext)) {
        throw new Error("useAuth must be used within an AuthProvider");
    }

    return authContext;
}

export function AuthProvider({children}: AuthProviderProps) {
    const [authenticated, setAuthenticated] = useState<AuthenticationStatus>("loading");
    const [authenticationRefreshNumber, setAuthenticationRefreshNumber] = useState(0);

    useEffect(() => {
        const controller = new AbortController();

        async function loadAuthentication() {
            setAuthenticated("loading");

            try {
                const userResponse = await fetch(
                    "/api/users/me",
                    {signal: controller.signal}
                )

                if (!(userResponse.ok)) {
                    if (userResponse.status === 401) {
                        if (!(controller.signal.aborted)) {
                            setAuthenticated("unauthenticated");
                            setCsrfToken(null);
                        }

                        return;
                    } else {
                        throw new Error(`Could not get authenticated user (${userResponse.status})`);
                    }
                }

                const csrfResponse = await fetch(
                    "/api/csrf",
                    {signal: controller.signal}
                )

                if (!(csrfResponse.ok)) {
                    if (csrfResponse.status === 401) {
                        if (!(controller.signal.aborted)) {
                            setAuthenticated("unauthenticated");
                            setCsrfToken(null);
                        }

                        return;
                    } else {
                        throw new Error(`Could not get CSRF token (${csrfResponse.status})`)
                    }
                }

                const csrfData = await csrfResponse.json();

                if (!(controller.signal.aborted)) {
                    setCsrfToken(
                        {
                            headerName: csrfData.headerName,
                            token: csrfData.token
                        }
                    )
                }

                if (!(controller.signal.aborted)) {
                    setAuthenticated("authenticated");
                }
            } catch (error) {
                if (!(controller.signal.aborted)) {
                    setAuthenticated("error");
                    setCsrfToken(null);
                }
            }
        }

        setLogout(() => {
            setAuthenticated("unauthenticated");
            setCsrfToken(null);
        });

        loadAuthentication();

        return () => {
            controller.abort()
            setLogout(null);
        }
    }, [authenticationRefreshNumber]);

    function retryAuthentication() {
        setAuthenticationRefreshNumber(refreshNumber => refreshNumber + 1);
    }

    return (
        <AuthContext.Provider value={{authenticated, setAuthenticated, retryAuthentication}}>
            {children}
        </AuthContext.Provider>
    )
}