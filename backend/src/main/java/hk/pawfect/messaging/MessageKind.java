package hk.pawfect.messaging;
 
/**
 * What a chat message contains. The names match the front end's MessageKind type exactly
 * (frontend/src/api/provisional.ts), so the JSON needs no translation.
 *
 * Cycle 1 only creates TEXT. PHOTO and VIDEO (report 3.4.2) and SYSTEM (automatic lines such as
 * "Request sent.") are declared now so the database and the API don't have to change when they are added.
 */
public enum MessageKind {
    TEXT,
    PHOTO,
    VIDEO,
    SYSTEM
}