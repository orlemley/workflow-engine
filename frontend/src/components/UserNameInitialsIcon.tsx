import "../css/components/UserNameInitialsIcon.css";

const iconColors = [
    { background: "#e0e7ff", color: "#3730a3" },
    { background: "#dcece3", color: "#286044" },
    { background: "#fce8db", color: "#934c28" },
    { background: "#ede4f6", color: "#694397" },
    { background: "#dbeafe", color: "#1e40af" },
    { background: "#fce7f3", color: "#9d174d" },
];

function getInitials(userName: string): string {
    return userName
        .trim()
        .split(/\s+/)
        .filter(Boolean)
        .slice(0, 2)
        .map(name => name[0])
        .join("")
        .toUpperCase();
}

function getIconColor(userId: string) {
    let hash = 0;

    for (let i = 0; i < userId.length; i++) {
        hash = userId.charCodeAt(i) + ((hash << 5) - hash);
    }

    return iconColors[Math.abs(hash) % iconColors.length];
}

type UserAvatarProps = {
    userId: string;
    userName: string;
}

export function UserNameInitialsIcon({userId, userName}: UserAvatarProps) {
    return (
        <span
            className="user-name-initials-icon"
            style={getIconColor(userId)}
        >
            {getInitials(userName)}
        </span>
    );
}