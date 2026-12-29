import {useEffect, useState} from "react";
import {apiFetch} from "../lib/api/wrapper.ts";
import {getApiErrorResponse} from "../utils/errorHandling.ts";
import type {ApiErrorResponse} from "../types/apiErrorResponse.ts";
import type {UserResponse} from "../types/users/userResponse.ts";
import type {Role} from "../types/roles/Role.ts";
import {UserNameInitialsIcon} from "./UserNameInitialsIcon.tsx";
import type {PermissionsResourceType} from "../types/roles/permissionsResourceType.ts";

import "../css/components/UserPermissionsAdder.css";

type UserPermissionsAdderProps<T extends Role> = {
    resourceType: PermissionsResourceType;
    resourceId: string;
    initialSelectedUserResponse: UserResponse | null;
    roles: readonly T[];
    onClose: () => void;
    onSuccess: () => void;
}

export function UserPermissionsAdder<T extends Role>({resourceType, resourceId, initialSelectedUserResponse, roles, onClose, onSuccess}: UserPermissionsAdderProps<T>) {
    const [searchQuery, setSearchQuery] = useState("");
    const [searchFocused, setSearchFocused] = useState(false);

    const [userResponses, setUserResponses] = useState<UserResponse[]>([]);
    const [selectedUserResponse, setSelectedUserResponse] = useState<UserResponse | null>(initialSelectedUserResponse);

    const [selectedRoles, setSelectedRoles] = useState<T[]>([]);

    const [currentRoles, setCurrentRoles] = useState<T[]>([]);
    const [loadingRoles, setLoadingRoles] = useState(false);
    const [rolesLoaded, setRolesLoaded] = useState(false);

    const [loading, setLoading] = useState(false);
    const [error, setError] = useState<string | null>(null);

    const [submitting, setSubmitting] = useState(false);

    const editableRoles = resourceType === "spaces"
        ? roles.filter(role => !(role === "OWNER"))
        : roles;

    useEffect(() => {
        const controller = new AbortController();

        async function loadSearch() {
            setLoading(true);

            try {
                const response = await apiFetch(
                    `/api/users/search?q=${searchQuery}`,
                    {signal: controller.signal}
                );

                if (!(response.ok)) {
                    const apiErrorResponse: ApiErrorResponse | null = await getApiErrorResponse(response);

                    throw new Error(apiErrorResponse?.message ?? "Could not perform search for users.");
                }

                const data: UserResponse[] = await response.json();

                if (!(controller.signal.aborted)) {
                    setUserResponses(data);
                }
            } catch (error) {
                if (!(controller.signal.aborted)) {
                    setError(error instanceof Error ? error.message : "Could not perform search for users.");
                }
            } finally {
                if (!(controller.signal.aborted)) {
                    setLoading(false);
                }
            }
        }

        loadSearch();

        return () => controller.abort();
    }, [searchQuery])

    useEffect(() => {
        setCurrentRoles([]);
        setSelectedRoles([]);
        setRolesLoaded(false);

        if (!(selectedUserResponse)) {
            setLoadingRoles(false);
            return;
        }

        const controller = new AbortController();

        async function loadRoles(userId: string) {
            setLoadingRoles(true);
            setError(null);

            try {
                const response = await apiFetch(
                    `/api/${resourceType}/${resourceId}/user-roles/${userId}`,
                    {signal: controller.signal}
                );

                if (!(response.ok)) {
                    const apiErrorResponse: ApiErrorResponse | null = await getApiErrorResponse(response);
                    throw new Error(apiErrorResponse?.message ?? "Could not retrieve user roles.");
                }

                const data: T[] = await response.json();

                if (!(controller.signal.aborted)) {
                    setCurrentRoles(data);

                    setSelectedRoles(
                        resourceType === "spaces"
                            ? data.filter(role => !(role === "OWNER"))
                            : data
                    );

                    setRolesLoaded(true);
                }
            } catch (error) {
                if (!(controller.signal.aborted)) {
                    setError(error instanceof Error ? error.message : "Could not retrieve user roles.");
                }
            } finally {
                if (!(controller.signal.aborted)) {
                    setLoadingRoles(false);
                }
            }
        }

        loadRoles(selectedUserResponse.userId);

        return () => controller.abort();
    }, [selectedUserResponse, resourceType, resourceId]);

    async function handleSubmit(event: React.FormEvent) {
        event.preventDefault();

        if (!(selectedUserResponse)) {
            return;
        }

        setSubmitting(true);
        setError(null);

        try {
            const commonBody = {
                userId: selectedUserResponse.userId
            }

            let body;

            if (resourceType === "workflows") {
                body = {
                    ...commonBody,
                    workflowRoles: selectedRoles
                }
            } else {
                body = {
                    ...commonBody,
                    spaceRoles: [
                        ...selectedRoles,
                        ...currentRoles.filter(role => role === "OWNER")
                    ]
                }
            }

            const response = await apiFetch(
                `/api/${resourceType}/${resourceId}/user-roles`,
                {
                    method: "PUT",
                    headers: {
                        "Content-Type": "application/json"
                    },
                    body: JSON.stringify(body)
                }
            );

            if (!(response.ok)) {
                const apiErrorResponse: ApiErrorResponse | null = await getApiErrorResponse(response);

                throw new Error(apiErrorResponse?.message ?? "Could not add permissions.");
            }

            onSuccess();
        } catch (error) {
            setError(error instanceof Error ? error.message : "Could not add permissions.");
        } finally {
            setSubmitting(false);
        }
    }

    return (
        <section className="user-permissions-adder">
            <h3>Add permission</h3>

            <form onSubmit={handleSubmit}>
                {error && <p role={"alert"}>{error}</p>}

                <label>
                    Find a user
                </label>

                <input
                    placeholder="Search for a user..."
                    value={searchQuery}
                    onChange={event => setSearchQuery(event.target.value)}
                    onFocus={() => setSearchFocused(true)}
                />

                {loading ? (
                    <p>Loading search results...</p>
                ) : selectedUserResponse ? (
                    <div className="permissions-selected-user">
                        <UserNameInitialsIcon
                            userId={selectedUserResponse.userId}
                            userName={selectedUserResponse.userName}
                        />

                        <span>{selectedUserResponse.userName}</span>

                        <button
                            className="permissions-deselect-user-button"
                            type="button"
                            onClick={() => {
                                setRolesLoaded(false);
                                setSelectedUserResponse(null);
                                setSearchQuery("");
                                setUserResponses([]);
                            }}
                        >
                            ×
                        </button>
                    </div>
                ) : (
                    searchFocused && (
                        <ul className="permissions-user-search-results">
                            {userResponses.map(userResponse => (
                                <li key={userResponse.userId}>
                                    <button
                                        className="user-search-result"
                                        type="button"
                                        onClick={() => {
                                            setRolesLoaded(false);
                                            setSelectedUserResponse(userResponse);
                                            setSearchFocused(false);
                                        }}
                                    >
                                        <UserNameInitialsIcon
                                            userId={userResponse.userId}
                                            userName={userResponse.userName}
                                        />

                                        <span>{userResponse.userName}</span>

                                        <span className="permissions-select-user-icon">+</span>
                                    </button>
                                </li>
                            ))}
                        </ul>
                    )
                )}

                {selectedUserResponse && loadingRoles && (
                    <p>Loading user roles...</p>
                )}

                {selectedUserResponse && rolesLoaded && !(loadingRoles) && (
                    <fieldset className="permissions-role-assignments">
                        <legend>Assign roles</legend>

                        {editableRoles.map(role => (
                            <label
                                key={role}
                                className="permissions-role-assignment"
                            >
                                <input
                                    type="checkbox"
                                    value={role}
                                    checked={selectedRoles.includes(role)}
                                    onChange={event => {
                                        if (event.target.checked) {
                                            setSelectedRoles(selectedRoles => [...selectedRoles, role]);
                                        } else {
                                            setSelectedRoles(selectedRoles => selectedRoles.filter(selectedRole => selectedRole !== role));
                                        }
                                    }}
                                >
                                </input>

                                <span>{role}</span>
                            </label>
                        ))}
                    </fieldset>
                )}

                <div className="permissions-adder-actions">
                    <button
                        className="permissions-adder-action-button"
                        type="button"
                        onClick={onClose}
                    >
                        Cancel
                    </button>

                    <button
                        type="submit"
                        disabled={
                            !(selectedUserResponse)
                            || !(rolesLoaded)
                            || loadingRoles
                            || submitting
                        }
                    >
                        {submitting ? "Adding..." : "Change Permissions"}
                    </button>
                </div>
            </form>
        </section>
    );
}