
package org.gamehosting.platform.dto.user;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ProfileUploadRequest {

    @NotBlank(message = "File type required")
    private String fileType;
}
