import {useEffect, useRef, useState} from "react";
import type {UserRolesResponse} from "../types/roles/userRolesResponse.ts";
import type {Role} from "../types/roles/Role.ts";
import {apiFetch} from "../lib/api/wrapper.ts";
import type {UserRolesResponseDto} from "../types/roles/userRolesResponseDto.ts";
import {UserNameInitialsIcon} from "./UserNameInitialsIcon.tsx";
import {UserPermissionsAdder} from "./UserPermissionsAdder.tsx";
import type {UserResponse} from "../types/users/userResponse.ts";
import {getApiErrorResponse} from "../utils/errorHandling.ts";
import type {ApiErrorResponse} from "../types/apiErrorResponse.ts";
import type {PermissionsResourceType} from "../types/roles/permissionsResourceType.ts";

import "../css/components/PermissionsModal.css";

type PermissionsModalProps<T extends Role> = {
    resourceType: PermissionsResourceType;
    resourceId: string;
    roles: readonly T[];
    onClose: () => void;
}

export function PermissionsModal<T extends Role>({resourceType, resourceId, roles, onClose}: PermissionsModalProps<T>) {
    const dialogRef = useRef<HTMLDialogElement>(null);

    const [userRolesResponses, setUserRolesResponses] = useState<UserRolesResponse<T>[] | null>(null);
    const [refreshNumber, setRefreshNumber] = useState(0);

    const [addingPermission, setAddingPermission] = useState(false);

    const [editingUser, setEditingUser] = useState<UserResponse | null>(null)
    const [editorLoading, setEditorLoading] = useState(false);
    const [editorError, setEditorError] = useState<string | null>(null);

    const [loading, setLoading] = useState(false);
    const [error, setError] = useState<string | null>(null);

    const isInitialLoading = (loading && (userRolesResponses === null));
    const isRefreshing = (loading && (userRolesResponses !== null));

    let responseRolesName: "workflowRoles" | "spaceRoles";

    if (resourceType === "workflows") {
        responseRolesName = "workflowRoles";
    } else {
        responseRolesName = "spaceRoles";
    }

    useEffect(() => {
        const dialog = dialogRef.current;
        dialog?.showModal();
        return () => dialog?.close();
    }, [])

    useEffect(() => {
        const controller = new AbortController();

        setLoading(true);
        setError(null);

        async function loadRoles() {
            try {
                const response = await apiFetch(
                    `/api/${resourceType}/${resourceId}/user-roles`,
                    {signal: controller.signal}
                );

                if (!(response.ok)) {
                    if (!(controller.signal.aborted)) {
                        throw new Error("Could not load user roles.");
                    }
                }

                const data = await response.json();

                const userRolesResponsesData: UserRolesResponse<T>[] = data.map(
                    (userRolesResponse: UserRolesResponseDto) => (
                        {
                            userId: userRolesResponse.userId,
                            userName: userRolesResponse.userName,
                            roles: userRolesResponse[responseRolesName]
                        }
                    )
                )

                if (!(controller.signal.aborted)) {
                    setUserRolesResponses(userRolesResponsesData);
                }
            } catch (error) {
                if (!(controller.signal.aborted)) {
                    setError(error instanceof Error ? error.message : "Could not load user roles.")
                }
            } finally {
                if (!(controller.signal.aborted)) {
                    setLoading(false);
                }
            }
        }

        loadRoles();

        return () => controller.abort();
    }, [resourceType, resourceId, refreshNumber])

    function refreshPermissions() {
        setRefreshNumber(number => number + 1);
    }

    function handleAddRole() {
        setEditingUser(null);
        setAddingPermission(true);
    }

    async function handleEditRoles(userRolesResponse: UserRolesResponse<T>) {
        setEditorLoading(true);
        setEditorError(null);

        try {
            const response = await apiFetch(`/api/users/${userRolesResponse.userId}`)

            if (!(response.ok)) {
                const apiErrorResponse: ApiErrorResponse | null = await getApiErrorResponse(response);

                throw new Error(apiErrorResponse?.message ?? "Could not get user.");
            }

            const data: UserResponse = await response.json();

            setEditingUser(data);
            setAddingPermission(true);
        } catch (error) {
            setEditorError(error instanceof Error ? error.message : "Could not get user.");
        } finally {
            setEditorLoading(false);
        }
    }

    return (
        <dialog
            ref={dialogRef}
            className="permissions-modal"
            onCancel={
                event => {
                    event.preventDefault();
                    onClose();
                }
            }
        >
            <h2 className="permissions-title"> Manage Permissions</h2>

            <button
                className="permissions-close-button"
                onClick={onClose}
            >
                ×
            </button>

            <div className="permissions-area">
                <div className="permissions-actions">
                    <h3 className="permissions-actions-heading">Users with access ({userRolesResponses?.length ?? 0})</h3>

                    <button
                        className="permissions-action-button"
                        onClick={handleAddRole}
                    >
                        + Add role
                    </button>
                </div>

                <div className="permissions-adder-area">
                    <p role="alert">{editorError}</p>

                    {editorLoading ? (
                        <p>Loading...</p>
                    ) : addingPermission ? (
                        <UserPermissionsAdder<T>
                            resourceType={resourceType}
                            resourceId={resourceId}
                            initialSelectedUserResponse={editingUser}
                            roles={roles}
                            onClose={() => setAddingPermission(false)}
                            onSuccess={() => {
                                setAddingPermission(false);
                                refreshPermissions();
                            }}
                        />
                    ) : null}
                </div>

                <div className="permissions-table-area">
                    {isInitialLoading && <p>Loading permissions...</p>}

                    {isRefreshing && <p>Updating permissions...</p>}

                    {error && <p role="alert">{error}</p>}

                    {userRolesResponses?.length === 0 && (
                        <tr>
                            <td colSpan={3}>
                                No users have access to this resource.
                            </td>
                        </tr>
                    )}

                    <table className="permissions-table">
                        <thead>
                            <tr>
                                <th>User</th>
                                <th>Roles</th>
                                <th>Actions</th>
                            </tr>
                        </thead>

                        <tbody>
                            {userRolesResponses?.map(userRolesResponse => (
                                <tr key={userRolesResponse.userId}>
                                    <th>
                                        <div className="permission-user">
                                            <UserNameInitialsIcon
                                                userId={userRolesResponse.userId}
                                                userName={userRolesResponse.userName}
                                            />

                                            <span>{userRolesResponse.userName}</span>
                                        </div>
                                    </th>

                                    <td>
                                        <ul className="permissions-user-role-list">
                                            {userRolesResponse.roles.map(role => (
                                                <li
                                                    key={role}
                                                    className="permissions-user-role"
                                                >
                                                    {role}
                                                </li>
                                            ))}
                                        </ul>
                                    </td>

                                    <td>
                                        <button
                                            className="permissions-user-config-button"
                                            onClick={() => handleEditRoles(userRolesResponse)}
                                        >
                                            ⋯
                                        </button>
                                    </td>
                                </tr>
                            ))}
                        </tbody>
                    </table>
                </div>
            </div>
        </dialog>
    );
}