import { useEffect, useState } from "react";

type ResourceListProps<T> = {
    url: string;
    getId: (item: T) => string;
    renderButton: (item: T) => React.ReactNode;
    onSelect: (item: T) => void;
};

function ResourceList<T>({url, getId, renderButton, onSelect,}: ResourceListProps<T>) {
    const [items, setItems] = useState<T[]>([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState<string | null>(null);

    useEffect(() => {
        fetch(url)
            .then((response) => {
                if (!response.ok) {
                    throw new Error("Could not load items");
                }

                return response.json();
            })
            .then((data: T[]) => {
                setItems(data);
            })
            .catch((error) => {
                setError(error.message);
            })
            .finally(() => {
                setLoading(false);
            });
    }, [url]);

    if (loading) {
        return <p>Loading...</p>;
    }

    if (error) {
        return <p>{error}</p>;
    }

    return (
        <div className="resource-list">
            {items.map((item) => (
                <button
                    className="resource-button"
                    key={getId(item)}
                    onClick={() => onSelect(item)}
                >
                    {renderButton(item)}
                </button>
            ))}
        </div>
    );
}

export default ResourceList;
