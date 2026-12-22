properties([
    buildDiscarder(logRotator(numToKeepStr: '5')),
    disableConcurrentBuilds(abortPrevious: true)
])

node('linux-amd64') {
    stage('Checkout') {
        infra.checkoutSCM()
    }

    stage('Build') {
        // The system Python refuses pip installs (PEP 668), so use a virtual environment.
        // It lives outside the checkout to keep the working tree clean for set.changelist.
        def venv = "${pwd(tmp: true)}/venv"
        sh "python3 -m venv '${venv}'"
        withEnv(["PATH+VENV=${venv}/bin"]) {
            sh 'pip install --upgrade pip'
            sh 'pip install -r requirements.txt'
            
            def args = ['clean', 'install', '-Dset.changelist']
            infra.runMaven(args, 25)
        }
    }

    stage('Archive') {
        junit '**/target/surefire-reports/TEST-*.xml'
        infra.prepareToPublishIncrementals()
    }
}

infra.maybePublishIncrementals()
