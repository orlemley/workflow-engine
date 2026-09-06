export type Schema = {
    type: string;
    nullable: boolean;
    restricted: boolean;
    allowedValues: unknown[];
    fields: Record<string, Schema>;
    elementSchema: Schema | null;
    allowsUnknownValues: boolean;
    unknownValuesSchema: Schema | null;
};