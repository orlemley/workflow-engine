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
        const controller = new AbortController();

        async function loadItems() {
            setLoading(true);
            setError(null);

            try {
                const response = await fetch(
                    url,
                    {signal: controller.signal}
                );

                if (!(response.ok)) {
                    throw new Error(`Could not load items (${response.status}).`);
                }

                const data: T[] = await response.json();

                if (!(controller.signal.aborted)) {
                    setItems(data);
                }
            } catch (error) {
                if (!(controller.signal.aborted)) {
                    setError(error instanceof Error ? error.message : "Could not load items.");
                }
            } finally {
                if (!controller.signal.aborted) {
                    setLoading(false);
                }
            }
        }

        void loadItems();

        return () => controller.abort();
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
