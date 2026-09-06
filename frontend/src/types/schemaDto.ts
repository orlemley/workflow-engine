export type SchemaDto = {
    type: string;
    nullable: boolean;
    restricted: boolean;
    allowedValues: unknown[];
    fields: Record<string, SchemaDto>;
    elementSchema: SchemaDto | null;
    allowsUnknownValues: boolean;
    unknownValuesSchema: SchemaDto | null;
};