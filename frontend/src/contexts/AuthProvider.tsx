import {createContext, useState, useEffect} from "react";
import type {ReactNode} from "react";
import {setLogout} from "../lib/api/wrapper.ts";

type AuthProviderProps = {
    children: ReactNode;
}

type AuthContextValue = {
    authenticated: boolean;
    setAuthenticated: (value: boolean) => void;
}

export const AuthContext = createContext<AuthContextValue | undefined>(undefined);

export function AuthProvider({children}: AuthProviderProps) {
    const [authenticated, setAuthenticated] = useState(false);

    useEffect(() => {
        setLogout(() => {
            setAuthenticated(false);
        });
    }, []);

    return (
        <AuthContext.Provider value={{authenticated, setAuthenticated}}>
            {children}
        </AuthContext.Provider>
    )
}