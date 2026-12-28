import {createContext, useState, useEffect, useContext} from "react";
import type {ReactNode} from "react";
import {setCsrfToken, setLogout} from "../../lib/api/wrapper.ts";
import type {AuthenticationStatus} from "./authenticationStatus.ts";
import {getApiErrorResponse} from "../../utils/errorHandling.ts";
import type {ApiErrorResponse} from "../../types/apiErrorResponse.ts";
import type {ApplicationMode} from "../../types/applicationmode/applicationMode.ts";
import type {ApplicationModeResponse} from "../../types/applicationmode/applicationModeResponse.ts";
import type {UserResponse} from "../../types/users/userResponse.ts";

type AuthProviderProps = {
    children: ReactNode;
}

type AuthContextValue = {
    authenticated: AuthenticationStatus;
    setAuthenticated: (value: AuthenticationStatus) => void;
    applicationMode: ApplicationMode | null;
    currentUser: UserResponse | null;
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
    const [applicationMode, setApplicationMode] = useState<ApplicationMode | null>(null);
    const [currentUser, setCurrentUser] = useState<UserResponse | null>(null);
    const [authenticationRefreshNumber, setAuthenticationRefreshNumber] = useState(0);

    useEffect(() => {
        const controller = new AbortController();

        async function loadAuthentication() {
            setAuthenticated("loading");
            setCurrentUser(null);
            setCsrfToken(null);

            try {
                const applicationModeResponse = await fetch(
                    "/api/application-mode",
                    {signal: controller.signal}
                )

                if (!(applicationModeResponse.ok)) {
                    const apiErrorResponse: ApiErrorResponse | null = await getApiErrorResponse(applicationModeResponse);

                    throw new Error(apiErrorResponse?.message ?? "Failed to get application mode");
                }

                const applicationModeData: ApplicationModeResponse = await applicationModeResponse.json();
                const fetchedApplicationMode: ApplicationMode = applicationModeData.applicationMode;

                if (!(controller.signal.aborted)) {
                    setApplicationMode(fetchedApplicationMode);
                }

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

                const userData: UserResponse = await userResponse.json();

                if (fetchedApplicationMode === "server") {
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
                }

                if (!(controller.signal.aborted)) {
                    setCurrentUser(userData);
                    setAuthenticated("authenticated");
                }
            } catch (error) {
                if (!(controller.signal.aborted)) {
                    setAuthenticated("error");
                    setCsrfToken(null);
                }
            }
        }

        loadAuthentication();

        return () => controller.abort();
    }, [authenticationRefreshNumber]);

    useEffect(() => {
        setLogout(() => {
            setCurrentUser(null);
            if (applicationMode === "desktop") {
                setAuthenticated("error");
            } else {
                setAuthenticated("unauthenticated");
            }

            setCsrfToken(null);
        });
    }, [applicationMode])


    function retryAuthentication() {
        setAuthenticationRefreshNumber(refreshNumber => refreshNumber + 1);
    }

    return (
        <AuthContext.Provider value={{authenticated, setAuthenticated, applicationMode, currentUser, retryAuthentication}}>
            {children}
        </AuthContext.Provider>
    )
}