package istad.co.deliveryservice.domain.status;

public enum HookTrigger {
    PRE_BUILD,
    POST_BUILD,
    PRE_DEPLOY,
    POST_DEPLOY,
    ON_SUCCESS,
    ON_FAILURE,
    ON_ROLLBACK
}
