
package org.gamehosting.platform.dto.user;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ProfileUploadConfirmRequest {

    @NotBlank(message = "File key required")
    private String fileKey;
}
