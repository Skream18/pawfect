package hk.pawfect.auth.provider;

/** What a person signs in with. Each {@link AuthenticationService} accepts the kind of credentials it understands. */
public sealed interface Credentials permits EmailPasswordCredentials, ThirdPartyCredentials {

    /** The name of the provider that checks these credentials (see {@link AuthenticationService#getProviderName()}). */
    String provider();
}
