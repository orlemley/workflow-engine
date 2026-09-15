package workflow.web.controllers;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class SpaController {

    @GetMapping(
            {
                    "/workflows",
                    "/workflows/{workflowId}",
                    "/compiled-workflows",
                    "/compiled-workflows/{compiledWorkflowId}",
                    "/workflow-runs",
                    "/workflow-runs/{workflowRunId}"
            }
    )
    public String forwardToReact() {
        return "forward:/index.html";
    }
}